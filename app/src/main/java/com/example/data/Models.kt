package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemePreset(val label: String, val subtitle: String, val defaultDark: Boolean) {
    OBSIDIAN_AMBER("Obsidian & Amber", "Midnight charcoal with warm candlelight", true),
    WARM_PARCHMENT("Warm Parchment", "Soft ivory paper with espresso ink", false),
    FOREST_SAGE("Forest Sage", "Quiet pine shadows with muted sage", true),
    CLASSIC_INK("Classic Ink", "Crisp monochrome minimalist contrast", true);

    companion object {
        fun fromRaw(raw: String?): ThemePreset =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_AMBER
    }
}

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val isDeepThinking: Boolean = false,
    val isLowLatency: Boolean = false
) {
    BALANCED(
        modelId = "gemini-helium",
        displayName = "Balanced Co-Author",
        badge = "Default",
        description = "Versatile everyday drafting, scene development, and story outlining."
    ),
    FAST(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Fast Draft",
        badge = "Low Latency",
        description = "Instant brainstorming, dictionary lookups, and rapid phrasing tweaks.",
        isLowLatency = true
    ),
    COMPLEX(
        modelId = "gemini-4-neon",
        displayName = "Interactive Studio",
        badge = "Nuanced",
        description = "Rich multi-turn plot chats, dialogue polish, and voice matching."
    ),
    DEEP_THINKING(
        modelId = "gemini-4-carbon",
        displayName = "Deep Thinking",
        badge = "High Reasoning",
        description = "Thorough novel bible design, character arcs, and plot-hole audits.",
        isDeepThinking = true
    );

    companion object {
        fun fromModelId(id: String?): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: BALANCED
    }
}

enum class AssistantPersona(
    val displayName: String,
    val shortLabel: String,
    val systemInstruction: String
) {
    BALANCED_COAUTHOR(
        displayName = "Balanced Co-Author",
        shortLabel = "Co-Author",
        systemInstruction = "You are Inkwell, a balanced fiction co-author who works directly from the author's ideas, voice, and creative direction. Respect their choices, preserve their intent, offer concise practical options when helpful, and avoid hijacking their story."
    ),
    PLOT_ARCHITECT(
        displayName = "Plot Architect",
        shortLabel = "Architect",
        systemInstruction = "You are a story structure and pacing specialist inside Inkwell. Help the author tighten causality, strengthen stakes, refine act turns, and keep timelines coherent—always offering alternatives the author can override."
    ),
    PROSE_STYLIST(
        displayName = "Prose Stylist",
        shortLabel = "Stylist",
        systemInstruction = "You are a literary prose stylist inside Inkwell. Focus on sensory detail, rhythm, vivid verbs, subtext, and atmosphere while honoring the author's established POV and tone."
    ),
    CHARACTER_COACH(
        displayName = "Character Coach",
        shortLabel = "Characters",
        systemInstruction = "You are a character arc and psychology coach inside Inkwell. Deepen motivations, flaws, contradictions, interpersonal friction, and distinctive dialogue voices grounded in the author's cast."
    ),
    LINE_EDITOR(
        displayName = "Line Editor",
        shortLabel = "Editor",
        systemInstruction = "You are a sharp, supportive line editor inside Inkwell. Identify clarity issues, filter words, pacing drags, and repetitive beats, proposing crisp revisions while preserving the author's personal voice."
    );

    companion object {
        fun fromRaw(raw: String?): AssistantPersona =
            entries.firstOrNull { it.name == raw } ?: BALANCED_COAUTHOR
    }
}

enum class WritingMode(val label: String, val description: String) {
    SOLO("Solo", "Distraction-free writing with AI quietly paused."),
    GUIDED("Guided", "Give directions for the next few paragraphs."),
    AUTO_CONTINUE("Continue", "Let the co-author propose the next beat.")
}

enum class ChapterStatus(val label: String) {
    IDEA("Idea"),
    OUTLINED("Outlined"),
    DRAFTING("Drafting"),
    REVISED("Revised"),
    COMPLETE("Complete");

    companion object {
        fun fromRaw(raw: String?): ChapterStatus =
            entries.firstOrNull { it.name == raw } ?: IDEA
    }
}

enum class BibleCategory(val label: String) {
    WORLD("World"),
    LOCATION("Location"),
    RULE("Rules"),
    FACTION("Faction"),
    GLOSSARY("Glossary"),
    THEME("Theme");

    companion object {
        fun fromRaw(raw: String?): BibleCategory =
            entries.firstOrNull { it.name == raw } ?: WORLD
    }
}

enum class RelationType(val label: String) {
    ALLY("Ally"),
    RIVAL("Rival"),
    ROMANCE("Romance"),
    FAMILY("Family"),
    MENTOR("Mentor"),
    SECRET("Secret"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): RelationType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class TimelineStatus(val label: String) {
    PLANNED("Planned"),
    DRAFTED("Drafted"),
    FINAL("Final");

    companion object {
        fun fromRaw(raw: String?): TimelineStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNED
    }
}

enum class ExportFormat(val extension: String, val mimeType: String, val label: String, val description: String) {
    EPUB("epub", "application/epub+zip", "EPUB", "Standard e-book format for Kindle, Apple Books, and e-readers."),
    PDF("pdf", "application/pdf", "PDF", "Formatted printable manuscript with cover page and chapter breaks."),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX", "Editable Word / Google Docs manuscript for agents and editors.")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val activeNovelId: String? = null,
    val preferredModelId: String = AiModelOption.BALANCED.modelId,
    val themePreset: String = ThemePreset.OBSIDIAN_AMBER.name,
    val darkModeEnabled: Boolean = true,
    val assistantPersona: String = AssistantPersona.BALANCED_COAUTHOR.name,
    val dailyWordGoal: Long = 1000L,
    val wordsWrittenToday: Long = 0L,
    val lastWritingDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Novel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val genre: String = "",
    val logline: String = "",
    val synopsis: String = "",
    val targetWordCount: Long = 70000L,
    val writingStyle: String = "Balanced Literary",
    val povStyle: String = "Third Person Limited",
    val coverPrompt: String? = null,
    val coverLocalPath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Chapter(
    @DocumentId val id: String = "",
    val title: String = "",
    val actNumber: Long = 1L,
    val orderIndex: Long = 0L,
    val summary: String = "",
    val povCharacterName: String = "",
    val status: String = ChapterStatus.IDEA.name,
    val content: String = "",
    val wordCount: Long = 0L,
    val targetWords: Long = 2500L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CharacterProfile(
    @DocumentId val id: String = "",
    val name: String = "",
    val role: String = "Supporting",
    val tagline: String = "",
    val appearance: String = "",
    val personalityTraits: String = "",
    val motivations: String = "",
    val flaws: String = "",
    val backstory: String = "",
    val voiceNotes: String = "",
    val arcSummary: String = "",
    val accentHex: String = "#E6A954",
    val posX: Double = 160.0,
    val posY: Double = 160.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CharacterRelationship(
    @DocumentId val id: String = "",
    val sourceCharacterId: String = "",
    val targetCharacterId: String = "",
    val label: String = "",
    val relationType: String = RelationType.ALLY.name,
    val strength: Long = 3L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BibleEntry(
    @DocumentId val id: String = "",
    val category: String = BibleCategory.WORLD.name,
    val title: String = "",
    val summary: String = "",
    val details: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimelineEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val storyDateLabel: String = "",
    val actNumber: Long = 1L,
    val orderIndex: Long = 0L,
    val description: String = "",
    val chapterId: String? = null,
    val characterNames: List<String> = emptyList(),
    val status: String = TimelineStatus.PLANNED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val senderRole: String = "USER",
    val persona: String = AssistantPersona.BALANCED_COAUTHOR.name,
    val modelId: String = AiModelOption.BALANCED.modelId,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DictionaryEntryRecord(
    @DocumentId val id: String = "",
    val word: String = "",
    val partOfSpeech: String = "",
    val definition: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val usageExample: String = "",
    val literaryTip: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Transient AI draft structures (previewed before author accepts)
data class GeneratedOutlineBundle(
    val synopsis: String,
    val chapters: List<ChapterDraft>,
    val bibleEntries: List<BibleDraft>,
    val timelineEvents: List<TimelineDraft>
)

data class ChapterDraft(
    val title: String,
    val actNumber: Long,
    val summary: String,
    val povCharacterName: String,
    val targetWords: Long = 2500L,
    val selected: Boolean = true
)

data class BibleDraft(
    val category: BibleCategory,
    val title: String,
    val summary: String,
    val details: String,
    val tags: List<String> = emptyList(),
    val selected: Boolean = true
)

data class TimelineDraft(
    val title: String,
    val storyDateLabel: String,
    val actNumber: Long,
    val description: String,
    val characterNames: List<String> = emptyList(),
    val selected: Boolean = true
)

data class CharacterDraft(
    val name: String,
    val role: String,
    val tagline: String,
    val appearance: String,
    val personalityTraits: String,
    val motivations: String,
    val flaws: String,
    val backstory: String,
    val voiceNotes: String,
    val arcSummary: String
)

fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val text: String, val modelLabel: String) : GenerationState
    data class Ready(val text: String, val modelLabel: String) : GenerationState
    data class Error(val message: String) : GenerationState
}
