package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiModelOption
import com.example.data.AiRepository
import com.example.data.AssistantPersona
import com.example.data.BibleCategory
import com.example.data.BibleEntry
import com.example.data.Chapter
import com.example.data.ChapterStatus
import com.example.data.CharacterDraft
import com.example.data.CharacterProfile
import com.example.data.CharacterRelationship
import com.example.data.ChatMessageRecord
import com.example.data.DictionaryEntryRecord
import com.example.data.ExportEngine
import com.example.data.ExportFormat
import com.example.data.ExportedFile
import com.example.data.GeneratedOutlineBundle
import com.example.data.GenerationState
import com.example.data.InkwellRepository
import com.example.data.LocalPrefs
import com.example.data.Novel
import com.example.data.PreferencesRepository
import com.example.data.RelationType
import com.example.data.ThemePreset
import com.example.data.TimelineEvent
import com.example.data.TimelineStatus
import com.example.data.UserProfile
import com.example.data.WritingMode
import com.example.data.countWords
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val localPath: String) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class InkwellViewModel(
    private val uid: String,
    private val repo: InkwellRepository,
    private val aiRepo: AiRepository,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val localPrefs: StateFlow<LocalPrefs> = prefsRepo.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalPrefs())

    val profile: StateFlow<UserProfile?> = repo.observeProfile(uid)
        .unwrapFirestoreErrors("profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val novels: StateFlow<List<Novel>> = repo.observeNovels(uid)
        .unwrapFirestoreErrors("novels")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedNovelId = MutableStateFlow<String?>(null)
    val selectedNovelId: StateFlow<String?> = _selectedNovelId.asStateFlow()

    private val _activeChapterId = MutableStateFlow<String?>(null)
    val activeChapterId: StateFlow<String?> = _activeChapterId.asStateFlow()

    val chapters: StateFlow<List<Chapter>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeChapters(uid, nId).unwrapFirestoreErrors("chapters")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val characters: StateFlow<List<CharacterProfile>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeCharacters(uid, nId).unwrapFirestoreErrors("characters")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val relationships: StateFlow<List<CharacterRelationship>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeRelationships(uid, nId).unwrapFirestoreErrors("relationships")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bibleEntries: StateFlow<List<BibleEntry>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeBibleEntries(uid, nId).unwrapFirestoreErrors("bible")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val timelineEvents: StateFlow<List<TimelineEvent>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeTimelineEvents(uid, nId).unwrapFirestoreErrors("timeline")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatMessages: StateFlow<List<ChatMessageRecord>> = _selectedNovelId
        .flatMapLatest { nId ->
            if (nId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeChatMessages(uid, nId).unwrapFirestoreErrors("chat")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dictionaryHistory: StateFlow<List<DictionaryEntryRecord>> = repo.observeDictionaryHistory(uid)
        .unwrapFirestoreErrors("dictionary")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Editor & Writing Mode State
    private val _writingMode = MutableStateFlow(WritingMode.GUIDED)
    val writingMode: StateFlow<WritingMode> = _writingMode.asStateFlow()

    private val _proseProposal = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val proseProposal: StateFlow<GenerationState> = _proseProposal.asStateFlow()

    private val _chatStreaming = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val chatStreaming: StateFlow<GenerationState> = _chatStreaming.asStateFlow()

    private val _activePersona = MutableStateFlow(AssistantPersona.BALANCED_COAUTHOR)
    val activePersona: StateFlow<AssistantPersona> = _activePersona.asStateFlow()

    private val _selectedModel = MutableStateFlow(AiModelOption.BALANCED)
    val selectedModel: StateFlow<AiModelOption> = _selectedModel.asStateFlow()

    private val _dictionaryResult = MutableStateFlow<DictionaryEntryRecord?>(null)
    val dictionaryResult: StateFlow<DictionaryEntryRecord?> = _dictionaryResult.asStateFlow()

    private val _dictionaryLoading = MutableStateFlow(false)
    val dictionaryLoading: StateFlow<Boolean> = _dictionaryLoading.asStateFlow()

    private val _dictionaryError = MutableStateFlow<String?>(null)
    val dictionaryError: StateFlow<String?> = _dictionaryError.asStateFlow()

    private val _outlineBundlePreview = MutableStateFlow<GeneratedOutlineBundle?>(null)
    val outlineBundlePreview: StateFlow<GeneratedOutlineBundle?> = _outlineBundlePreview.asStateFlow()

    private val _outlineGenerating = MutableStateFlow(false)
    val outlineGenerating: StateFlow<Boolean> = _outlineGenerating.asStateFlow()

    private val _characterDraftPreview = MutableStateFlow<CharacterDraft?>(null)
    val characterDraftPreview: StateFlow<CharacterDraft?> = _characterDraftPreview.asStateFlow()

    private val _characterGenerating = MutableStateFlow(false)
    val characterGenerating: StateFlow<Boolean> = _characterGenerating.asStateFlow()

    private val _plotAuditState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val plotAuditState: StateFlow<GenerationState> = _plotAuditState.asStateFlow()

    private val _coverGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val coverGenState: StateFlow<ImageGenState> = _coverGenState.asStateFlow()

    private val _exportBusy = MutableStateFlow(false)
    val exportBusy: StateFlow<Boolean> = _exportBusy.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private var saveChapterJob: Job? = null
    private var proseGenJob: Job? = null
    private var chatJob: Job? = null
    private var lastSavedWordCountMap = mutableMapOf<String, Int>()

    init {
        viewModelScope.launch {
            repo.ensureUserProfile()
        }
        viewModelScope.launch {
            localPrefs.collect { prefs ->
                _selectedModel.value = AiModelOption.fromModelId(prefs.preferredModelId)
            }
        }
        viewModelScope.launch {
            profile.collect { prof ->
                if (prof != null) {
                    _activePersona.value = AssistantPersona.fromRaw(prof.assistantPersona)
                    if (_selectedNovelId.value == null && !prof.activeNovelId.isNullOrBlank()) {
                        _selectedNovelId.value = prof.activeNovelId
                    }
                }
            }
        }
        viewModelScope.launch {
            novels.collect { list ->
                val current = _selectedNovelId.value
                if (list.isNotEmpty() && (current == null || list.none { it.id == current })) {
                    _selectedNovelId.value = list.first().id
                }
            }
        }
        viewModelScope.launch {
            chapters.collect { list ->
                list.forEach { ch ->
                    if (!lastSavedWordCountMap.containsKey(ch.id)) {
                        lastSavedWordCountMap[ch.id] = ch.wordCount.toInt()
                    }
                }
                val current = _activeChapterId.value
                if (list.isNotEmpty() && (current == null || list.none { it.id == current })) {
                    _activeChapterId.value = list.first().id
                }
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.unwrapFirestoreErrors(label: String): kotlinx.coroutines.flow.Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _errorMessage.value = "Sync issue loading $label: ${(fsError ?: error).localizedMessage ?: "Please check your connection."}"
        }

    fun dismissError() {
        _errorMessage.value = null
    }

    fun activeNovel(): Novel? {
        val list = novels.value
        val id = _selectedNovelId.value
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    fun activeChapter(): Chapter? {
        val list = chapters.value
        val id = _activeChapterId.value
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    fun selectNovel(novelId: String) {
        _selectedNovelId.value = novelId
        _activeChapterId.value = null
        _proseProposal.value = GenerationState.Idle
        _plotAuditState.value = GenerationState.Idle
        viewModelScope.launch {
            repo.updateProfilePreferences(activeNovelId = novelId)
        }
    }

    fun selectChapter(chapterId: String) {
        _activeChapterId.value = chapterId
        _proseProposal.value = GenerationState.Idle
    }

    fun setWritingMode(mode: WritingMode) {
        _writingMode.value = mode
    }

    fun setAiModel(option: AiModelOption) {
        _selectedModel.value = option
        viewModelScope.launch {
            prefsRepo.setPreferredModel(option.modelId)
            repo.updateProfilePreferences(preferredModelId = option.modelId)
            _events.emit("Model switched to ${option.displayName}")
        }
    }

    fun setPersona(persona: AssistantPersona) {
        _activePersona.value = persona
        viewModelScope.launch {
            repo.updateProfilePreferences(assistantPersona = persona)
        }
    }

    fun setTheme(preset: ThemePreset, darkMode: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTheme(preset, darkMode)
            repo.updateProfilePreferences(themePreset = preset, darkModeEnabled = darkMode)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDarkMode(enabled)
            repo.updateProfilePreferences(darkModeEnabled = enabled)
        }
    }

    fun setEditorAppearance(fontScale: Float, useSerif: Boolean) {
        viewModelScope.launch {
            prefsRepo.setEditorAppearance(fontScale, useSerif)
        }
    }

    fun setDailyWordGoal(goal: Long) {
        viewModelScope.launch {
            repo.updateProfilePreferences(dailyWordGoal = goal)
                .onSuccess { _events.emit("Daily goal updated to $goal words") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun todayWordsCount(): Int {
        val prof = profile.value ?: return 0
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return if (prof.lastWritingDate == today) prof.wordsWrittenToday.toInt() else 0
    }

    // --- Novel CRUD ---

    fun createNovel(
        title: String,
        genre: String,
        logline: String,
        synopsis: String,
        targetWords: Long,
        writingStyle: String,
        povStyle: String
    ) {
        viewModelScope.launch {
            _syncing.value = true
            repo.createNovel(title, genre, logline, synopsis, targetWords, writingStyle, povStyle)
                .onSuccess { newId ->
                    _selectedNovelId.value = newId
                    repo.addChapter(
                        novelId = newId,
                        title = "Chapter 1: Opening Scene",
                        actNumber = 1L,
                        orderIndex = 0L,
                        summary = "Introduce your protagonist, their ordinary world, and the first spark of conflict.",
                        povCharacterName = "",
                        status = ChapterStatus.IDEA
                    )
                    _events.emit("Created \"$title\"")
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to create novel." }
            _syncing.value = false
        }
    }

    fun updateNovelDetails(
        novelId: String,
        title: String,
        genre: String,
        logline: String,
        synopsis: String,
        targetWords: Long,
        writingStyle: String,
        povStyle: String
    ) {
        viewModelScope.launch {
            _syncing.value = true
            repo.updateNovel(
                novelId,
                mapOf(
                    "title" to title.trim().take(160).ifEmpty { "Untitled Novel" },
                    "genre" to genre.trim().take(80),
                    "logline" to logline.trim().take(600),
                    "synopsis" to synopsis.trim().take(15000),
                    "targetWordCount" to targetWords.coerceIn(500L, 500000L),
                    "writingStyle" to writingStyle.trim().take(120),
                    "povStyle" to povStyle.trim().take(80)
                )
            )
                .onSuccess { _events.emit("Saved novel details") }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _syncing.value = false
        }
    }

    fun deleteNovel(novelId: String) {
        viewModelScope.launch {
            repo.deleteNovel(novelId)
                .onSuccess {
                    if (_selectedNovelId.value == novelId) _selectedNovelId.value = null
                    _events.emit("Novel deleted")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    // --- Chapter CRUD & Auto-Save ---

    fun saveChapterContentDebounced(chapterId: String, content: String) {
        val novelId = activeNovel()?.id ?: return
        saveChapterJob?.cancel()
        saveChapterJob = viewModelScope.launch {
            delay(850L)
            saveChapterContentImmediate(novelId, chapterId, content)
        }
    }

    fun saveChapterContentNow(chapterId: String, content: String) {
        val novelId = activeNovel()?.id ?: return
        saveChapterJob?.cancel()
        viewModelScope.launch {
            saveChapterContentImmediate(novelId, chapterId, content)
        }
    }

    private suspend fun saveChapterContentImmediate(novelId: String, chapterId: String, content: String) {
        val newWords = countWords(content)
        val prevWords = lastSavedWordCountMap[chapterId] ?: newWords
        val delta = newWords - prevWords
        _syncing.value = true
        repo.updateChapter(novelId = novelId, chapterId = chapterId, content = content)
            .onSuccess {
                lastSavedWordCountMap[chapterId] = newWords
                if (delta > 0) repo.recordWordsWrittenDelta(delta)
            }
            .onFailure { _errorMessage.value = "Auto-save failed: ${it.localizedMessage}" }
        _syncing.value = false
    }

    fun addChapter(title: String, actNumber: Long, summary: String, pov: String, targetWords: Long = 2500L) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            val order = chapters.value.size.toLong()
            repo.addChapter(novelId, title, actNumber, order, summary, pov, ChapterStatus.OUTLINED, "", targetWords)
                .onSuccess { newId ->
                    _activeChapterId.value = newId
                    _events.emit("Added chapter")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun updateChapterMeta(
        chapterId: String,
        title: String,
        actNumber: Long,
        summary: String,
        pov: String,
        status: ChapterStatus,
        targetWords: Long
    ) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.updateChapter(
                novelId = novelId,
                chapterId = chapterId,
                title = title,
                actNumber = actNumber,
                summary = summary,
                povCharacterName = pov,
                status = status,
                targetWords = targetWords
            )
                .onSuccess { _events.emit("Chapter updated") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun moveChapter(chapterId: String, moveUp: Boolean) {
        val novelId = activeNovel()?.id ?: return
        val currentList = chapters.value.sortedBy { it.orderIndex }
        val idx = currentList.indexOfFirst { it.id == chapterId }
        if (idx == -1) return
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in currentList.indices) return
        val a = currentList[idx]
        val b = currentList[targetIdx]
        viewModelScope.launch {
            repo.updateChapter(novelId, a.id, orderIndex = b.orderIndex)
            repo.updateChapter(novelId, b.id, orderIndex = a.orderIndex)
        }
    }

    fun deleteChapter(chapterId: String) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.deleteChapter(novelId, chapterId)
                .onSuccess {
                    if (_activeChapterId.value == chapterId) _activeChapterId.value = null
                    _events.emit("Chapter removed")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    // --- Real-Time AI Chapter Prose Generation ---

    fun generateChapterProposal(
        authorDirection: String,
        stylePreset: String,
        characterArcFocus: String
    ) {
        val novel = activeNovel() ?: run {
            _errorMessage.value = "Create or select a novel first."
            return
        }
        val chapter = activeChapter() ?: run {
            _errorMessage.value = "Add a chapter first."
            return
        }
        proseGenJob?.cancel()
        proseGenJob = viewModelScope.launch {
            _proseProposal.value = GenerationState.Loading
            val res = aiRepo.streamChapterProse(
                novel = novel,
                chapter = chapter,
                characters = characters.value,
                bibleEntries = bibleEntries.value,
                mode = _writingMode.value,
                authorDirection = authorDirection,
                stylePreset = stylePreset,
                characterArcFocus = characterArcFocus,
                modelOption = _selectedModel.value,
                persona = _activePersona.value,
                onChunk = { accumulated, modelLabel ->
                    _proseProposal.value = GenerationState.Streaming(accumulated, modelLabel)
                }
            )
            res.onSuccess { text ->
                _proseProposal.value = GenerationState.Ready(text, _selectedModel.value.displayName)
            }.onFailure { err ->
                _proseProposal.value = GenerationState.Error(err.localizedMessage ?: "Generation failed.")
            }
        }
    }

    fun cancelProseGeneration() {
        proseGenJob?.cancel()
        _proseProposal.value = GenerationState.Idle
    }

    fun dismissProposal() {
        _proseProposal.value = GenerationState.Idle
    }

    // --- Outline & Bible Generation ---

    fun generateOutlineFromBeats(plotBeats: String, chapterCount: Int) {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _outlineGenerating.value = true
            aiRepo.generateOutlineAndBible(novel, plotBeats, chapterCount, _selectedModel.value)
                .onSuccess { bundle -> _outlineBundlePreview.value = bundle }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to generate outline." }
            _outlineGenerating.value = false
        }
    }

    fun dismissOutlinePreview() {
        _outlineBundlePreview.value = null
    }

    fun applyOutlineBundle(bundle: GeneratedOutlineBundle, replaceSynopsis: Boolean) {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _syncing.value = true
            if (replaceSynopsis && bundle.synopsis.isNotBlank()) {
                repo.updateNovel(novel.id, mapOf("synopsis" to bundle.synopsis))
            }
            var nextChapterOrder = chapters.value.size.toLong()
            bundle.chapters.filter { it.selected }.forEach { ch ->
                repo.addChapter(
                    novelId = novel.id,
                    title = ch.title,
                    actNumber = ch.actNumber,
                    orderIndex = nextChapterOrder++,
                    summary = ch.summary,
                    povCharacterName = ch.povCharacterName,
                    status = ChapterStatus.OUTLINED,
                    content = "",
                    targetWords = ch.targetWords
                )
            }
            bundle.bibleEntries.filter { it.selected }.forEach { b ->
                repo.saveBibleEntry(
                    novelId = novel.id,
                    entryId = null,
                    category = b.category,
                    title = b.title,
                    summary = b.summary,
                    details = b.details,
                    tags = b.tags
                )
            }
            var nextEventOrder = timelineEvents.value.size.toLong()
            bundle.timelineEvents.filter { it.selected }.forEach { ev ->
                repo.saveTimelineEvent(
                    novelId = novel.id,
                    eventId = null,
                    title = ev.title,
                    storyDateLabel = ev.storyDateLabel,
                    actNumber = ev.actNumber,
                    orderIndex = nextEventOrder++,
                    description = ev.description,
                    chapterId = null,
                    characterNames = ev.characterNames,
                    status = TimelineStatus.PLANNED
                )
            }
            _outlineBundlePreview.value = null
            _syncing.value = false
            _events.emit("Applied approved outline & bible entries")
        }
    }

    // --- Characters & Relationships ---

    fun generateCharacterFromTraits(nameHint: String, roleHint: String, traitsPrompt: String) {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _characterGenerating.value = true
            aiRepo.generateCharacterDetails(novel, nameHint, roleHint, traitsPrompt, _selectedModel.value)
                .onSuccess { draft -> _characterDraftPreview.value = draft }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Character generation failed." }
            _characterGenerating.value = false
        }
    }

    fun dismissCharacterDraft() {
        _characterDraftPreview.value = null
    }

    fun saveCharacter(
        characterId: String?,
        name: String,
        role: String,
        tagline: String,
        appearance: String,
        personalityTraits: String,
        motivations: String,
        flaws: String,
        backstory: String,
        voiceNotes: String,
        arcSummary: String,
        accentHex: String
    ) {
        val novelId = activeNovel()?.id ?: return
        val existing = characters.value.firstOrNull { it.id == characterId }
        val count = characters.value.size
        val defaultX = existing?.posX ?: (140.0 + (count % 3) * 190.0)
        val defaultY = existing?.posY ?: (140.0 + (count / 3) * 190.0)
        viewModelScope.launch {
            repo.saveCharacter(
                novelId, characterId, name, role, tagline, appearance,
                personalityTraits, motivations, flaws, backstory, voiceNotes, arcSummary,
                accentHex, defaultX, defaultY
            )
                .onSuccess {
                    _characterDraftPreview.value = null
                    _events.emit("Saved character \"$name\"")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun updateCharacterNodePosition(characterId: String, x: Double, y: Double) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.updateCharacterPosition(novelId, characterId, x, y)
        }
    }

    fun deleteCharacter(characterId: String) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.deleteCharacter(novelId, characterId)
                .onSuccess { _events.emit("Character deleted") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun saveRelationship(
        relationshipId: String?,
        sourceId: String,
        targetId: String,
        label: String,
        type: RelationType,
        strength: Long,
        notes: String
    ) {
        val novelId = activeNovel()?.id ?: return
        if (sourceId == targetId) {
            _errorMessage.value = "Choose two different characters for a relationship."
            return
        }
        viewModelScope.launch {
            repo.saveRelationship(novelId, relationshipId, sourceId, targetId, label, type, strength, notes)
                .onSuccess { _events.emit("Relationship saved") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun deleteRelationship(relationshipId: String) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.deleteRelationship(novelId, relationshipId)
                .onSuccess { _events.emit("Relationship removed") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    // --- Novel Bible ---

    fun saveBibleEntry(
        entryId: String?,
        category: BibleCategory,
        title: String,
        summary: String,
        details: String,
        tagsRaw: String
    ) {
        val novelId = activeNovel()?.id ?: return
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repo.saveBibleEntry(novelId, entryId, category, title, summary, details, tags)
                .onSuccess { _events.emit("Saved bible entry") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun deleteBibleEntry(entryId: String) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.deleteBibleEntry(novelId, entryId)
                .onSuccess { _events.emit("Entry removed") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    // --- Timeline ---

    fun saveTimelineEvent(
        eventId: String?,
        title: String,
        storyDateLabel: String,
        actNumber: Long,
        description: String,
        chapterId: String?,
        characterNamesRaw: String,
        status: TimelineStatus
    ) {
        val novelId = activeNovel()?.id ?: return
        val existingOrder = timelineEvents.value.firstOrNull { it.id == eventId }?.orderIndex
            ?: timelineEvents.value.size.toLong()
        val chars = characterNamesRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repo.saveTimelineEvent(
                novelId, eventId, title, storyDateLabel, actNumber, existingOrder,
                description, chapterId, chars, status
            )
                .onSuccess { _events.emit("Timeline event saved") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun moveTimelineEvent(eventId: String, moveUp: Boolean) {
        val novelId = activeNovel()?.id ?: return
        val sorted = timelineEvents.value.sortedBy { it.orderIndex }
        val idx = sorted.indexOfFirst { it.id == eventId }
        if (idx == -1) return
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in sorted.indices) return
        val a = sorted[idx]
        val b = sorted[targetIdx]
        viewModelScope.launch {
            repo.saveTimelineEvent(novelId, a.id, a.title, a.storyDateLabel, a.actNumber, b.orderIndex, a.description, a.chapterId, a.characterNames, TimelineStatus.fromRaw(a.status))
            repo.saveTimelineEvent(novelId, b.id, b.title, b.storyDateLabel, b.actNumber, a.orderIndex, b.description, b.chapterId, b.characterNames, TimelineStatus.fromRaw(b.status))
        }
    }

    fun deleteTimelineEvent(eventId: String) {
        val novelId = activeNovel()?.id ?: return
        viewModelScope.launch {
            repo.deleteTimelineEvent(novelId, eventId)
                .onSuccess { _events.emit("Timeline event removed") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun runPlotAudit() {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _plotAuditState.value = GenerationState.Loading
            val res = aiRepo.runDeepPlotAudit(
                novel = novel,
                chapters = chapters.value,
                characters = characters.value,
                timeline = timelineEvents.value,
                onChunk = { text ->
                    _plotAuditState.value = GenerationState.Streaming(text, AiModelOption.DEEP_THINKING.displayName)
                }
            )
            res.onSuccess { text ->
                _plotAuditState.value = GenerationState.Ready(text, AiModelOption.DEEP_THINKING.displayName)
            }.onFailure { err ->
                _plotAuditState.value = GenerationState.Error(err.localizedMessage ?: "Audit failed.")
            }
        }
    }

    fun dismissPlotAudit() {
        _plotAuditState.value = GenerationState.Idle
    }

    // --- Co-Author Multi-Turn Chat ---

    fun sendChatMessage(message: String) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        val novel = activeNovel() ?: run {
            _errorMessage.value = "Create or select a novel to chat with your co-author."
            return
        }
        val currentHistory = chatMessages.value
        val persona = _activePersona.value
        val model = _selectedModel.value

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            repo.addChatMessage(novel.id, "USER", persona, model.modelId, clean)
            _chatStreaming.value = GenerationState.Loading
            val res = aiRepo.sendCoAuthorChat(
                novel = novel,
                chapters = chapters.value,
                characters = characters.value,
                bibleEntries = bibleEntries.value,
                historyMessages = currentHistory,
                userMessage = clean,
                persona = persona,
                modelOption = model,
                onChunk = { text, label ->
                    _chatStreaming.value = GenerationState.Streaming(text, label)
                }
            )
            res.onSuccess { reply ->
                repo.addChatMessage(novel.id, "MODEL", persona, model.modelId, reply)
                _chatStreaming.value = GenerationState.Idle
            }.onFailure { err ->
                _chatStreaming.value = GenerationState.Error(err.localizedMessage ?: "Chat failed.")
            }
        }
    }

    fun clearChat() {
        val novelId = activeNovel()?.id ?: return
        val ids = chatMessages.value.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.clearChatHistory(novelId, ids)
                .onSuccess { _events.emit("Conversation cleared") }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    // --- Dictionary ---

    fun lookupWord(word: String) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _dictionaryLoading.value = true
            _dictionaryError.value = null
            aiRepo.lookupDictionaryWord(clean, activeNovel()?.genre.orEmpty())
                .onSuccess { entry ->
                    _dictionaryResult.value = entry
                    repo.saveDictionaryEntry(entry)
                }
                .onFailure { err ->
                    _dictionaryError.value = err.localizedMessage ?: "Lookup failed."
                }
            _dictionaryLoading.value = false
        }
    }

    fun selectDictionaryHistoryItem(entry: DictionaryEntryRecord) {
        _dictionaryResult.value = entry
        _dictionaryError.value = null
    }

    // --- Cover Studio ---

    fun generateCoverArt(context: Context, promptDescription: String) {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _coverGenState.value = ImageGenState.Loading
            aiRepo.generateNovelCover(novel, promptDescription)
                .onSuccess { bitmap ->
                    val savedPath = saveCoverBitmap(context, novel.id, bitmap)
                    if (savedPath != null) {
                        repo.updateNovel(
                            novel.id,
                            mapOf("coverLocalPath" to savedPath, "coverPrompt" to promptDescription.take(1000))
                        )
                        _coverGenState.value = ImageGenState.Success(savedPath)
                        _events.emit("Novel cover updated")
                    } else {
                        _coverGenState.value = ImageGenState.Error("Failed to save generated cover locally.")
                    }
                }
                .onFailure { err ->
                    _coverGenState.value = ImageGenState.Error(err.localizedMessage ?: "Cover generation failed.")
                }
        }
    }

    fun importUploadedCover(context: Context, uri: Uri) {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            _coverGenState.value = ImageGenState.Loading
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "covers").apply { mkdirs() }
                    val file = File(dir, "cover_${novel.id}_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(file).use { output -> input.copyTo(output) }
                    }
                    file.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                repo.updateNovel(novel.id, mapOf("coverLocalPath" to savedPath))
                _coverGenState.value = ImageGenState.Success(savedPath)
                _events.emit("Uploaded cover saved")
            } else {
                _coverGenState.value = ImageGenState.Error("Could not read selected image.")
            }
        }
    }

    fun removeCover() {
        val novel = activeNovel() ?: return
        viewModelScope.launch {
            repo.updateNovel(novel.id, mapOf("coverLocalPath" to ""))
                .onSuccess {
                    _coverGenState.value = ImageGenState.Idle
                    _events.emit("Cover reset to default")
                }
        }
    }

    fun resetCoverState() {
        _coverGenState.value = ImageGenState.Idle
    }

    private suspend fun saveCoverBitmap(context: Context, novelId: String, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "covers").apply { mkdirs() }
                val file = File(dir, "cover_${novelId}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                file.absolutePath
            }.getOrNull()
        }

    // --- Export ---

    fun exportForShare(
        context: Context,
        format: ExportFormat,
        selectedChapterIds: Set<String>,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        onReady: (ExportedFile) -> Unit
    ) {
        val novel = activeNovel() ?: return
        val authorName = profile.value?.displayName?.ifBlank { "Author" } ?: "Author"
        val chosen = chapters.value.filter { selectedChapterIds.isEmpty() || it.id in selectedChapterIds }
        viewModelScope.launch {
            _exportBusy.value = true
            ExportEngine.exportToCache(context, novel, chosen, authorName, format, includeCover, includeSynopsis)
                .onSuccess { exported -> onReady(exported) }
                .onFailure { _errorMessage.value = "Export failed: ${it.localizedMessage}" }
            _exportBusy.value = false
        }
    }

    fun exportToStream(
        format: ExportFormat,
        selectedChapterIds: Set<String>,
        includeCover: Boolean,
        includeSynopsis: Boolean,
        outputStream: OutputStream
    ) {
        val novel = activeNovel() ?: return
        val authorName = profile.value?.displayName?.ifBlank { "Author" } ?: "Author"
        val chosen = chapters.value.filter { selectedChapterIds.isEmpty() || it.id in selectedChapterIds }
        viewModelScope.launch {
            _exportBusy.value = true
            ExportEngine.writeToOutputStream(novel, chosen, authorName, format, includeCover, includeSynopsis, outputStream)
                .onSuccess { _events.emit("Saved ${format.label} manuscript") }
                .onFailure { _errorMessage.value = "Export failed: ${it.localizedMessage}" }
            withContext(Dispatchers.IO) { runCatching { outputStream.close() } }
            _exportBusy.value = false
        }
    }
}
