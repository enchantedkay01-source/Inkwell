package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "InkwellAI"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 32_000L
private const val DEEP_THINKING_TIMEOUT_MS = 58_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiRepository {

    private val modelCache = mutableMapOf<String, GenerativeModel>()

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun textModel(
        option: AiModelOption,
        systemInstruction: String? = null
    ): GenerativeModel {
        val key = "text_${option.modelId}_${systemInstruction?.hashCode() ?: 0}"
        return modelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = option.modelId,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = when {
                            option.isDeepThinking -> ThinkingLevel.HIGH
                            option.isLowLatency -> ThinkingLevel.MINIMAL
                            else -> ThinkingLevel.LOW
                        }
                    }
                    // CRITICAL: Never set maxOutputTokens on gemini-4-carbon (HIGH thinking).
                },
                systemInstruction = systemInstruction?.let { content { text(it) } }
            )
        }
    }

    private fun fallbackFastModel(systemInstruction: String? = null): GenerativeModel =
        textModel(AiModelOption.FAST, systemInstruction)

    private val coverImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private suspend fun <T> runWithFallback(
        primaryOption: AiModelOption,
        systemInstruction: String? = null,
        block: suspend (GenerativeModel, AiModelOption) -> T
    ): T {
        val primary = textModel(primaryOption, systemInstruction)
        if (primaryOption.isDeepThinking) {
            return withTimeout(DEEP_THINKING_TIMEOUT_MS) { block(primary, primaryOption) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryOption) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ${primaryOption.modelId} timed out; falling back to fast model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) || primaryOption == AiModelOption.FAST) {
                throw e
            }
            Log.w(TAG, "Transient failure on ${primaryOption.modelId}; falling back to fast model", e)
        }
        val fallback = fallbackFastModel(systemInstruction)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, AiModelOption.FAST) }
    }

    // 1. Streaming Prose Generation (Guided or Auto-Continue)
    suspend fun streamChapterProse(
        novel: Novel,
        chapter: Chapter,
        characters: List<CharacterProfile>,
        bibleEntries: List<BibleEntry>,
        mode: WritingMode,
        authorDirection: String,
        stylePreset: String,
        characterArcFocus: String,
        modelOption: AiModelOption,
        persona: AssistantPersona,
        onChunk: (accumulated: String, modelLabel: String) -> Unit
    ): Result<String> {
        return try {
            val charSummary = characters.take(8).joinToString("\n") {
                "- ${it.name} (${it.role}): ${it.tagline}. Traits: ${it.personalityTraits}. Arc: ${it.arcSummary}"
            }.ifBlank { "No characters defined yet." }

            val bibleSummary = bibleEntries.take(8).joinToString("\n") {
                "- [${it.category}] ${it.title}: ${it.summary}"
            }.ifBlank { "No bible entries yet." }

            val trailingProse = chapter.content.takeLast(2400)
            val modeGuidance = when (mode) {
                WritingMode.GUIDED -> "AUTHOR DIRECTION (follow strictly): $authorDirection"
                WritingMode.AUTO_CONTINUE -> "Continue the narrative naturally based on the preceding prose, active chapter summary, and character arcs. Offer an engaging 2-4 paragraph continuation."
                WritingMode.SOLO -> "Offer a subtle 1-2 paragraph continuation only when requested: $authorDirection"
            }

            val prompt = buildString {
                appendLine("NOVEL: ${novel.title} | Genre: ${novel.genre} | POV: ${novel.povStyle}")
                appendLine("STYLE TARGET: ${stylePreset.ifBlank { novel.writingStyle }}")
                if (characterArcFocus.isNotBlank()) {
                    appendLine("CHARACTER ARC FOCUS: $characterArcFocus")
                }
                appendLine("SYNOPSIS: ${novel.synopsis.take(1200)}")
                appendLine("CAST:\n$charSummary")
                appendLine("NOVEL BIBLE:\n$bibleSummary")
                appendLine("ACTIVE CHAPTER: ${chapter.title} (Act ${chapter.actNumber})")
                appendLine("CHAPTER BEAT SUMMARY: ${chapter.summary}")
                appendLine()
                appendLine(modeGuidance)
                appendLine()
                if (trailingProse.isNotBlank()) {
                    appendLine("EXISTING CHAPTER PROSE (continue seamlessly from here—do not repeat):")
                    appendLine(trailingProse)
                } else {
                    appendLine("This chapter is blank. Write the opening paragraphs.")
                }
                appendLine()
                appendLine("Return ONLY story prose ready to insert into the manuscript. No preamble, no markdown headings, no meta-commentary.")
            }

            val text = runWithFallback(
                primaryOption = modelOption,
                systemInstruction = persona.systemInstruction
            ) { model, activeOption ->
                val acc = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onChunk(acc.toString(), activeOption.displayName)
                    }
                }
                acc.toString().trim()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("The model returned an empty passage."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Prose stream timed out", e)
            Result.failure(Exception("Drafting timed out. Please try again or pick Fast Draft."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Prose generation failed", e)
            Result.failure(e)
        }
    }

    // 2. Multi-turn Co-Author Chat (Streaming)
    suspend fun sendCoAuthorChat(
        novel: Novel?,
        chapters: List<Chapter>,
        characters: List<CharacterProfile>,
        bibleEntries: List<BibleEntry>,
        historyMessages: List<ChatMessageRecord>,
        userMessage: String,
        persona: AssistantPersona,
        modelOption: AiModelOption,
        onChunk: (accumulated: String, modelLabel: String) -> Unit
    ): Result<String> {
        return try {
            val contextBlock = if (novel != null) {
                buildString {
                    appendLine("Active Novel: \"${novel.title}\" (${novel.genre}, ${novel.povStyle}, Style: ${novel.writingStyle}).")
                    if (novel.logline.isNotBlank()) appendLine("Logline: ${novel.logline}")
                    if (novel.synopsis.isNotBlank()) appendLine("Synopsis: ${novel.synopsis.take(1000)}")
                    if (characters.isNotEmpty()) {
                        appendLine("Cast: " + characters.take(8).joinToString("; ") { "${it.name} (${it.role})" })
                    }
                    if (chapters.isNotEmpty()) {
                        appendLine("Chapters (${chapters.size}): " + chapters.take(10).joinToString("; ") { it.title })
                    }
                    if (bibleEntries.isNotEmpty()) {
                        appendLine("Bible entries: " + bibleEntries.take(8).joinToString("; ") { it.title })
                    }
                }
            } else {
                "No active novel selected yet. Help the author brainstorm a new story idea."
            }

            val fullSystem = "${persona.systemInstruction}\n\nSTORY CONTEXT:\n$contextBlock"
            val chatHistory = mutableListOf<Content>()
            historyMessages.takeLast(14).forEach { msg ->
                val role = if (msg.senderRole == "MODEL") "model" else "user"
                if (msg.text.isNotBlank()) {
                    chatHistory.add(content(role) { text(msg.text) })
                }
            }

            val reply = runWithFallback(
                primaryOption = modelOption,
                systemInstruction = fullSystem
            ) { model, activeOption ->
                val chat = model.startChat(history = chatHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onChunk(acc.toString(), activeOption.displayName)
                    }
                }
                acc.toString().trim()
            }
            if (reply.isBlank()) {
                Result.failure(IllegalStateException("The co-author returned an empty message."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Co-author chat timed out", e)
            Result.failure(Exception("Response timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Co-author chat failed", e)
            Result.failure(e)
        }
    }

    // 3. Low-Latency Built-in Dictionary & Thesaurus Lookup (gemini-3.5-flash-lite)
    suspend fun lookupDictionaryWord(
        word: String,
        novelGenre: String
    ): Result<DictionaryEntryRecord> {
        val schema = Schema.obj(
            properties = mapOf(
                "word" to Schema.string(description = "Canonical word"),
                "partOfSpeech" to Schema.string(description = "noun, verb, adjective, adverb, idiom, etc."),
                "definition" to Schema.string(description = "Clear, concise dictionary definition"),
                "synonyms" to Schema.array(Schema.string(), description = "Up to 6 precise literary synonyms"),
                "antonyms" to Schema.array(Schema.string(), description = "Up to 4 antonyms"),
                "usageExample" to Schema.string(description = "Vivid one-sentence fiction example using the word"),
                "literaryTip" to Schema.string(description = "Short tip on tone or nuance for fiction writers")
            )
        )
        return try {
            val model = Firebase.ai.generativeModel(
                modelName = AiModelOption.FAST.modelId,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = 1024
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                }
            )
            val prompt = "Define \"$word\" for a novelist writing in the \"${novelGenre.ifBlank { "general fiction" }}\" genre. Include crisp synonyms, antonyms, a vivid example sentence, and a brief literary usage tip."
            val jsonStr = withTimeout(20_000L) {
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonStr)
            Result.success(
                DictionaryEntryRecord(
                    word = json.optString("word", word.trim()),
                    partOfSpeech = json.optString("partOfSpeech", ""),
                    definition = json.optString("definition", ""),
                    synonyms = json.optJSONArray("synonyms").toStringList(),
                    antonyms = json.optJSONArray("antonyms").toStringList(),
                    usageExample = json.optString("usageExample", ""),
                    literaryTip = json.optString("literaryTip", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Dictionary lookup timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dictionary lookup failed", e)
            Result.failure(e)
        }
    }

    // 4. Structured Character Expansion from Prompts & Traits
    suspend fun generateCharacterDetails(
        novel: Novel,
        nameHint: String,
        roleHint: String,
        traitsPrompt: String,
        modelOption: AiModelOption
    ): Result<CharacterDraft> {
        val schema = Schema.obj(
            properties = mapOf(
                "name" to Schema.string(),
                "role" to Schema.string(),
                "tagline" to Schema.string(description = "One-line compelling hook"),
                "appearance" to Schema.string(),
                "personalityTraits" to Schema.string(),
                "motivations" to Schema.string(),
                "flaws" to Schema.string(),
                "backstory" to Schema.string(),
                "voiceNotes" to Schema.string(description = "Dialogue rhythm, habits, and vocabulary"),
                "arcSummary" to Schema.string(description = "Beginning -> midpoint shift -> ending transformation")
            )
        )
        return try {
            val chosen = if (modelOption.isDeepThinking) AiModelOption.BALANCED else modelOption
            val prompt = """Create a richly detailed character profile grounded in the author's ideas.
Novel: "${novel.title}" (${novel.genre}). Synopsis: ${novel.synopsis.take(800)}
Name hint: ${nameHint.ifBlank { "Suggest a fitting name" }}
Role hint: ${roleHint.ifBlank { "Supporting" }}
Author's prompt & traits: $traitsPrompt"""

            val jsonStr = runStructuredJson(chosen, schema, prompt, maxTokens = 4096)
            val json = JSONObject(jsonStr)
            Result.success(
                CharacterDraft(
                    name = json.optString("name", nameHint.ifBlank { "New Character" }),
                    role = json.optString("role", roleHint.ifBlank { "Supporting" }),
                    tagline = json.optString("tagline", ""),
                    appearance = json.optString("appearance", ""),
                    personalityTraits = json.optString("personalityTraits", traitsPrompt),
                    motivations = json.optString("motivations", ""),
                    flaws = json.optString("flaws", ""),
                    backstory = json.optString("backstory", ""),
                    voiceNotes = json.optString("voiceNotes", ""),
                    arcSummary = json.optString("arcSummary", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Character generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Character generation failed", e)
            Result.failure(e)
        }
    }

    // 5. Generate Complete Novel Outline, Bible & Timeline from User Plot Beats
    suspend fun generateOutlineAndBible(
        novel: Novel,
        plotBeats: String,
        chapterCount: Int,
        modelOption: AiModelOption
    ): Result<GeneratedOutlineBundle> {
        val schema = Schema.obj(
            properties = mapOf(
                "synopsis" to Schema.string(description = "Polished main synopsis of 2-3 paragraphs"),
                "chapters" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(),
                            "actNumber" to Schema.integer(),
                            "summary" to Schema.string(),
                            "povCharacterName" to Schema.string(),
                            "targetWords" to Schema.integer()
                        )
                    )
                ),
                "bibleEntries" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "category" to Schema.enumeration(BibleCategory.entries.map { it.name }),
                            "title" to Schema.string(),
                            "summary" to Schema.string(),
                            "details" to Schema.string(),
                            "tags" to Schema.array(Schema.string())
                        )
                    )
                ),
                "timelineEvents" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(),
                            "storyDateLabel" to Schema.string(),
                            "actNumber" to Schema.integer(),
                            "description" to Schema.string(),
                            "characterNames" to Schema.array(Schema.string())
                        )
                    )
                )
            )
        )
        return try {
            val prompt = """Expand the author's plot points and story beats into a structured novel blueprint.
Novel: "${novel.title}" | Genre: ${novel.genre} | POV: ${novel.povStyle}
Desired chapters: ${chapterCount.coerceIn(3, 10)}
Author's plot points & story beats:
$plotBeats

Create:
1. A cohesive main synopsis faithful to the author's direction.
2. ${chapterCount.coerceIn(3, 10)} chapter outline cards spanning Acts 1-3.
3. 4 to 6 Novel Bible entries covering world rules, locations, factions, or themes.
4. 5 to 8 chronological timeline events tied to the plot beats."""

            val useModel = if (modelOption.isDeepThinking) AiModelOption.DEEP_THINKING else AiModelOption.BALANCED
            val jsonStr = if (useModel.isDeepThinking) {
                // High thinking mode: no maxOutputTokens cap
                val model = Firebase.ai.generativeModel(
                    modelName = useModel.modelId,
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.HIGH }
                    }
                )
                withTimeout(DEEP_THINKING_TIMEOUT_MS) {
                    val buf = StringBuilder()
                    model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
                    buf.toString()
                }
            } else {
                runStructuredJson(useModel, schema, prompt, maxTokens = 8192)
            }

            val root = JSONObject(jsonStr)
            val chaptersArr = root.optJSONArray("chapters") ?: JSONArray()
            val chapters = (0 until chaptersArr.length()).mapNotNull { i ->
                val obj = chaptersArr.optJSONObject(i) ?: return@mapNotNull null
                ChapterDraft(
                    title = obj.optString("title", "Chapter ${i + 1}"),
                    actNumber = obj.optLong("actNumber", 1L).coerceIn(1L, 12L),
                    summary = obj.optString("summary", ""),
                    povCharacterName = obj.optString("povCharacterName", ""),
                    targetWords = obj.optLong("targetWords", 2500L).coerceIn(500L, 15000L)
                )
            }

            val bibleArr = root.optJSONArray("bibleEntries") ?: JSONArray()
            val bible = (0 until bibleArr.length()).mapNotNull { i ->
                val obj = bibleArr.optJSONObject(i) ?: return@mapNotNull null
                BibleDraft(
                    category = BibleCategory.fromRaw(obj.optString("category")),
                    title = obj.optString("title", "Entry"),
                    summary = obj.optString("summary", ""),
                    details = obj.optString("details", ""),
                    tags = obj.optJSONArray("tags").toStringList()
                )
            }

            val timeArr = root.optJSONArray("timelineEvents") ?: JSONArray()
            val timeline = (0 until timeArr.length()).mapNotNull { i ->
                val obj = timeArr.optJSONObject(i) ?: return@mapNotNull null
                TimelineDraft(
                    title = obj.optString("title", "Event"),
                    storyDateLabel = obj.optString("storyDateLabel", "Act ${obj.optLong("actNumber", 1L)}"),
                    actNumber = obj.optLong("actNumber", 1L).coerceIn(1L, 12L),
                    description = obj.optString("description", ""),
                    characterNames = obj.optJSONArray("characterNames").toStringList()
                )
            }

            Result.success(
                GeneratedOutlineBundle(
                    synopsis = root.optString("synopsis", novel.synopsis),
                    chapters = chapters,
                    bibleEntries = bible,
                    timelineEvents = timeline
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Outline generation timed out. Try fewer chapters or Fast Draft."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Outline & bible generation failed", e)
            Result.failure(e)
        }
    }

    // 6. Deep Thinking Plot & Pacing Audit (gemini-4-carbon, ThinkingLevel.HIGH, no maxOutputTokens)
    suspend fun runDeepPlotAudit(
        novel: Novel,
        chapters: List<Chapter>,
        characters: List<CharacterProfile>,
        timeline: List<TimelineEvent>,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val prompt = buildString {
                appendLine("Perform a deep structural, pacing, continuity, and character-arc audit for this novel.")
                appendLine("Keep the tone constructive and give the author clear, optional recommendations they can choose to adopt or override.")
                appendLine()
                appendLine("NOVEL: ${novel.title} (${novel.genre})")
                appendLine("SYNOPSIS: ${novel.synopsis}")
                appendLine("CHAPTERS:\n" + chapters.joinToString("\n") {
                    "Act ${it.actNumber} - ${it.title} [${it.status}]: ${it.summary}"
                })
                appendLine("TIMELINE:\n" + timeline.joinToString("\n") {
                    "[${it.storyDateLabel}] ${it.title}: ${it.description}"
                })
                appendLine("CAST:\n" + characters.joinToString("\n") {
                    "${it.name} (${it.role}) — Motivation: ${it.motivations} | Flaw: ${it.flaws} | Arc: ${it.arcSummary}"
                })
                appendLine()
                appendLine("Cover: 1) Continuity & Timeline Gaps, 2) Pacing & Act Tension, 3) Character Arc Payoffs, 4) Three Concrete Suggestions.")
            }

            val model = textModel(
                AiModelOption.DEEP_THINKING,
                AssistantPersona.PLOT_ARCHITECT.systemInstruction
            )
            val result = withTimeout(DEEP_THINKING_TIMEOUT_MS) {
                val acc = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onChunk(acc.toString())
                    }
                }
                acc.toString().trim()
            }
            if (result.isBlank()) Result.failure(IllegalStateException("Audit returned empty output."))
            else Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Deep plot audit timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Deep plot audit failed", e)
            Result.failure(e)
        }
    }

    // 7. AI Novel Cover Generation (gemini-nano-banana-2.1, realistic 60s timeout, NO mock fallback!)
    suspend fun generateNovelCover(
        novel: Novel,
        promptDescription: String
    ): Result<Bitmap> {
        return try {
            val fullPrompt = buildString {
                append("Stunning literary book cover artwork, vertical composition, rich atmospheric lighting, ")
                append("no embedded text, no title letters, no watermarks. ")
                append("Genre mood: ${novel.genre.ifBlank { "Literary fiction" }}. ")
                append("Scene & palette direction: $promptDescription")
            }
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = coverImageModel.generateContent(fullPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("No cover image was returned by the model."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Cover generation timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Result.failure(Exception("Image generation quota exceeded. AI cover generation requires a Firebase Blaze plan or available quota."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cover generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun runStructuredJson(
        primaryOption: AiModelOption,
        schema: Schema,
        prompt: String,
        maxTokens: Int
    ): String {
        val primary = Firebase.ai.generativeModel(
            modelName = primaryOption.modelId,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = if (primaryOption.isLowLatency) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
                }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = AiModelOption.FAST.modelId,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                primary.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
                buf.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Structured JSON timed out on ${primaryOption.modelId}; falling back")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) || primaryOption == AiModelOption.FAST) throw e
            Log.w(TAG, "Transient failure on structured JSON; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            fallback.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
            buf.toString()
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx)?.takeIf { it.isNotBlank() }
        }
    }
}
