package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InkwellRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your library.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun novelsCol(uid: String) = userDoc(uid).collection("novels")
    private fun novelDoc(uid: String, novelId: String) = novelsCol(uid).document(novelId)

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operation, path)
        }
        throw error
    }

    // --- Profile ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
            val uid = user.uid
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName ?: "Author").take(100),
                    "email" to (user.email ?: "").take(200),
                    "photoUrl" to user.photoUrl?.toString()?.take(1000),
                    "preferredModelId" to AiModelOption.BALANCED.modelId,
                    "themePreset" to ThemePreset.OBSIDIAN_AMBER.name,
                    "darkModeEnabled" to true,
                    "assistantPersona" to AssistantPersona.BALANCED_COAUTHOR.name,
                    "dailyWordGoal" to 1000L,
                    "wordsWrittenToday" to 0L,
                    "lastWritingDate" to todayIso(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        activeNovelId: String? = null,
        preferredModelId: String? = null,
        themePreset: ThemePreset? = null,
        darkModeEnabled: Boolean? = null,
        assistantPersona: AssistantPersona? = null,
        dailyWordGoal: Long? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            activeNovelId?.let { updates["activeNovelId"] = it.take(128) }
            preferredModelId?.let { updates["preferredModelId"] = it.take(64) }
            themePreset?.let { updates["themePreset"] = it.name }
            darkModeEnabled?.let { updates["darkModeEnabled"] = it }
            assistantPersona?.let { updates["assistantPersona"] = it.name }
            dailyWordGoal?.let { updates["dailyWordGoal"] = it.coerceIn(50L, 100000L) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordWordsWrittenDelta(deltaWords: Int): Result<Unit> {
        if (deltaWords <= 0) return Result.success(Unit)
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            val today = todayIso()
            val existingDate = snap.getString("lastWritingDate").orEmpty()
            val existingCount = (snap.get("wordsWrittenToday") as? Number)?.toLong() ?: 0L
            val newCount = if (existingDate == today) existingCount + deltaWords else deltaWords.toLong()
            ref.update(
                mapOf(
                    "wordsWrittenToday" to newCount.coerceIn(0L, 500000L),
                    "lastWritingDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Novels ---

    fun observeNovels(uid: String): Flow<List<Novel>> = flow {
        val path = "users/$uid/novels"
        emitAll(
            novelsCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Novel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createNovel(
        title: String,
        genre: String,
        logline: String,
        synopsis: String,
        targetWordCount: Long = 70000L,
        writingStyle: String = "Balanced Literary",
        povStyle: String = "Third Person Limited"
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Novel title cannot be empty." }
            val ref = novelsCol(uid).document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "genre" to genre.trim().take(80),
                "logline" to logline.trim().take(600),
                "synopsis" to synopsis.trim().take(15000),
                "targetWordCount" to targetWordCount.coerceIn(500L, 500000L),
                "writingStyle" to writingStyle.trim().take(120).ifEmpty { "Balanced Literary" },
                "povStyle" to povStyle.trim().take(80).ifEmpty { "Third Person Limited" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            userDoc(uid).update(
                mapOf("activeNovelId" to ref.id, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNovel(
        novelId: String,
        updates: Map<String, Any?>
    ): Result<Unit> {
        var path = "users/novels/$novelId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId)
            path = ref.path
            val cleanUpdates = updates
                .filterKeys { it != "id" && it != "userId" && it != "createdAt" }
                .filterValues { it != null }
                .toMutableMap()
            cleanUpdates["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(cleanUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNovel(novelId: String): Result<Unit> {
        var path = "users/novels/$novelId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Chapters ---

    fun observeChapters(uid: String, novelId: String): Flow<List<Chapter>> = flow {
        val path = "users/$uid/novels/$novelId/chapters"
        emitAll(
            novelDoc(uid, novelId).collection("chapters")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Chapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addChapter(
        novelId: String,
        title: String,
        actNumber: Long,
        orderIndex: Long,
        summary: String,
        povCharacterName: String,
        status: ChapterStatus = ChapterStatus.OUTLINED,
        content: String = "",
        targetWords: Long = 2500L
    ): Result<String> {
        var path = "users/novels/$novelId/chapters"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("chapters").document()
            path = ref.path
            val cleanContent = content.take(250000)
            val payload = mapOf(
                "title" to title.trim().take(160).ifEmpty { "Untitled Chapter" },
                "actNumber" to actNumber.coerceIn(1L, 12L),
                "orderIndex" to orderIndex.coerceIn(0L, 500L),
                "summary" to summary.trim().take(4000),
                "povCharacterName" to povCharacterName.trim().take(120),
                "status" to status.name,
                "content" to cleanContent,
                "wordCount" to countWords(cleanContent).toLong().coerceIn(0L, 100000L),
                "targetWords" to targetWords.coerceIn(100L, 50000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            novelDoc(uid, novelId).update("updatedAt", FieldValue.serverTimestamp()).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChapter(
        novelId: String,
        chapterId: String,
        title: String? = null,
        actNumber: Long? = null,
        orderIndex: Long? = null,
        summary: String? = null,
        povCharacterName: String? = null,
        status: ChapterStatus? = null,
        content: String? = null,
        targetWords: Long? = null
    ): Result<Unit> {
        var path = "users/novels/$novelId/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("chapters").document(chapterId)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.let { updates["title"] = it.trim().take(160).ifEmpty { "Untitled Chapter" } }
            actNumber?.let { updates["actNumber"] = it.coerceIn(1L, 12L) }
            orderIndex?.let { updates["orderIndex"] = it.coerceIn(0L, 500L) }
            summary?.let { updates["summary"] = it.trim().take(4000) }
            povCharacterName?.let { updates["povCharacterName"] = it.trim().take(120) }
            status?.let { updates["status"] = it.name }
            content?.let {
                val safe = it.take(250000)
                updates["content"] = safe
                updates["wordCount"] = countWords(safe).toLong().coerceIn(0L, 100000L)
            }
            targetWords?.let { updates["targetWords"] = it.coerceIn(100L, 50000L) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChapter(novelId: String, chapterId: String): Result<Unit> {
        var path = "users/novels/$novelId/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("chapters").document(chapterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Characters ---

    fun observeCharacters(uid: String, novelId: String): Flow<List<CharacterProfile>> = flow {
        val path = "users/$uid/novels/$novelId/characters"
        emitAll(
            novelDoc(uid, novelId).collection("characters")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CharacterProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveCharacter(
        novelId: String,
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
        accentHex: String = "#E6A954",
        posX: Double = 160.0,
        posY: Double = 160.0
    ): Result<String> {
        var path = "users/novels/$novelId/characters"
        return try {
            val uid = requireUserId()
            val col = novelDoc(uid, novelId).collection("characters")
            val ref = if (characterId.isNullOrBlank()) col.document() else col.document(characterId)
            path = ref.path
            val baseMap = mutableMapOf<String, Any>(
                "name" to name.trim().take(120).ifEmpty { "Unnamed Character" },
                "role" to role.trim().take(60).ifEmpty { "Supporting" },
                "tagline" to tagline.trim().take(240),
                "appearance" to appearance.trim().take(2000),
                "personalityTraits" to personalityTraits.trim().take(2000),
                "motivations" to motivations.trim().take(2000),
                "flaws" to flaws.trim().take(2000),
                "backstory" to backstory.trim().take(6000),
                "voiceNotes" to voiceNotes.trim().take(2000),
                "arcSummary" to arcSummary.trim().take(4000),
                "accentHex" to accentHex.take(12).ifEmpty { "#E6A954" },
                "posX" to posX.coerceIn(-4900.0, 4900.0),
                "posY" to posY.coerceIn(-4900.0, 4900.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (characterId.isNullOrBlank()) {
                baseMap["createdAt"] = FieldValue.serverTimestamp()
                ref.set(baseMap).await()
            } else {
                ref.update(baseMap).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (characterId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCharacterPosition(novelId: String, characterId: String, x: Double, y: Double): Result<Unit> {
        var path = "users/novels/$novelId/characters/$characterId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("characters").document(characterId)
            path = ref.path
            ref.update(
                mapOf(
                    "posX" to x.coerceIn(-4900.0, 4900.0),
                    "posY" to y.coerceIn(-4900.0, 4900.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(novelId: String, characterId: String): Result<Unit> {
        var path = "users/novels/$novelId/characters/$characterId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("characters").document(characterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Relationships ---

    fun observeRelationships(uid: String, novelId: String): Flow<List<CharacterRelationship>> = flow {
        val path = "users/$uid/novels/$novelId/relationships"
        emitAll(
            novelDoc(uid, novelId).collection("relationships")
                .snapshots()
                .map { snap -> snap.toObjects(CharacterRelationship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveRelationship(
        novelId: String,
        relationshipId: String?,
        sourceId: String,
        targetId: String,
        label: String,
        type: RelationType,
        strength: Long,
        notes: String
    ): Result<Unit> {
        var path = "users/novels/$novelId/relationships"
        return try {
            val uid = requireUserId()
            val col = novelDoc(uid, novelId).collection("relationships")
            val ref = if (relationshipId.isNullOrBlank()) col.document() else col.document(relationshipId)
            path = ref.path
            val data = mutableMapOf<String, Any>(
                "sourceCharacterId" to sourceId.take(128),
                "targetCharacterId" to targetId.take(128),
                "label" to label.trim().take(80).ifEmpty { type.label },
                "relationType" to type.name,
                "strength" to strength.coerceIn(1L, 5L),
                "notes" to notes.trim().take(1500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (relationshipId.isNullOrBlank()) {
                data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data).await()
            } else {
                ref.update(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRelationship(novelId: String, relationshipId: String): Result<Unit> {
        var path = "users/novels/$novelId/relationships/$relationshipId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("relationships").document(relationshipId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Novel Bible ---

    fun observeBibleEntries(uid: String, novelId: String): Flow<List<BibleEntry>> = flow {
        val path = "users/$uid/novels/$novelId/bibleEntries"
        emitAll(
            novelDoc(uid, novelId).collection("bibleEntries")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BibleEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.category }, { it.title.lowercase() }))
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveBibleEntry(
        novelId: String,
        entryId: String?,
        category: BibleCategory,
        title: String,
        summary: String,
        details: String,
        tags: List<String>
    ): Result<Unit> {
        var path = "users/novels/$novelId/bibleEntries"
        return try {
            val uid = requireUserId()
            val col = novelDoc(uid, novelId).collection("bibleEntries")
            val ref = if (entryId.isNullOrBlank()) col.document() else col.document(entryId)
            path = ref.path
            val data = mutableMapOf<String, Any>(
                "category" to category.name,
                "title" to title.trim().take(160).ifEmpty { "Untitled Entry" },
                "summary" to summary.trim().take(1000),
                "details" to details.trim().take(12000),
                "tags" to tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(15),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (entryId.isNullOrBlank()) {
                data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data).await()
            } else {
                ref.update(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBibleEntry(novelId: String, entryId: String): Result<Unit> {
        var path = "users/novels/$novelId/bibleEntries/$entryId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("bibleEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Timeline Events ---

    fun observeTimelineEvents(uid: String, novelId: String): Flow<List<TimelineEvent>> = flow {
        val path = "users/$uid/novels/$novelId/timelineEvents"
        emitAll(
            novelDoc(uid, novelId).collection("timelineEvents")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(TimelineEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveTimelineEvent(
        novelId: String,
        eventId: String?,
        title: String,
        storyDateLabel: String,
        actNumber: Long,
        orderIndex: Long,
        description: String,
        chapterId: String?,
        characterNames: List<String>,
        status: TimelineStatus
    ): Result<Unit> {
        var path = "users/novels/$novelId/timelineEvents"
        return try {
            val uid = requireUserId()
            val col = novelDoc(uid, novelId).collection("timelineEvents")
            val ref = if (eventId.isNullOrBlank()) col.document() else col.document(eventId)
            path = ref.path
            val data = mutableMapOf<String, Any?>(
                "title" to title.trim().take(160).ifEmpty { "Untitled Event" },
                "storyDateLabel" to storyDateLabel.trim().take(100),
                "actNumber" to actNumber.coerceIn(1L, 12L),
                "orderIndex" to orderIndex.coerceIn(0L, 1000L),
                "description" to description.trim().take(4000),
                "chapterId" to chapterId?.take(128)?.takeIf { it.isNotBlank() },
                "characterNames" to characterNames.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (eventId.isNullOrBlank()) {
                data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data.filterValues { it != null }).await()
            } else {
                ref.update(data.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimelineEvent(novelId: String, eventId: String): Result<Unit> {
        var path = "users/novels/$novelId/timelineEvents/$eventId"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("timelineEvents").document(eventId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Co-Author Chat ---

    fun observeChatMessages(uid: String, novelId: String): Flow<List<ChatMessageRecord>> = flow {
        val path = "users/$uid/novels/$novelId/chatMessages"
        emitAll(
            novelDoc(uid, novelId).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addChatMessage(
        novelId: String,
        senderRole: String,
        persona: AssistantPersona,
        modelId: String,
        text: String
    ): Result<Unit> {
        var path = "users/novels/$novelId/chatMessages"
        return try {
            val uid = requireUserId()
            val ref = novelDoc(uid, novelId).collection("chatMessages").document()
            path = ref.path
            val payload = mapOf(
                "senderRole" to if (senderRole == "MODEL") "MODEL" else "USER",
                "persona" to persona.name,
                "modelId" to modelId.take(64),
                "text" to text.trim().take(20000).ifEmpty { " " },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(novelId: String, messageIds: List<String>): Result<Unit> {
        var path = "users/novels/$novelId/chatMessages"
        return try {
            val uid = requireUserId()
            val col = novelDoc(uid, novelId).collection("chatMessages")
            val batch = db.batch()
            messageIds.take(400).forEach { id -> batch.delete(col.document(id)) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Dictionary History ---

    fun observeDictionaryHistory(uid: String): Flow<List<DictionaryEntryRecord>> = flow {
        val path = "users/$uid/dictionaryHistory"
        emitAll(
            userDoc(uid).collection("dictionaryHistory")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(DictionaryEntryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveDictionaryEntry(entry: DictionaryEntryRecord): Result<Unit> {
        var path = "users/dictionaryHistory"
        return try {
            val uid = requireUserId()
            val safeId = entry.word.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\-_]"), "_")
                .trim('_')
                .take(80)
                .ifEmpty { "term" }
            val ref = userDoc(uid).collection("dictionaryHistory").document(safeId)
            path = ref.path
            val existingSnap = ref.get().await()
            val data = mutableMapOf<String, Any>(
                "word" to entry.word.trim().take(100),
                "partOfSpeech" to entry.partOfSpeech.trim().take(60),
                "definition" to entry.definition.trim().take(2000),
                "synonyms" to entry.synonyms.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(20),
                "antonyms" to entry.antonyms.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(20),
                "usageExample" to entry.usageExample.trim().take(1000),
                "literaryTip" to entry.literaryTip.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists()) {
                ref.update(data).await()
            } else {
                data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
