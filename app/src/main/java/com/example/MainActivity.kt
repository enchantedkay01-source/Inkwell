package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.AiRepository
import com.example.data.Chapter
import com.example.data.InkwellRepository
import com.example.data.Novel
import com.example.data.PreferencesRepository
import com.example.ui.AuthScreen
import com.example.ui.CastScreen
import com.example.ui.ChapterEditorDialog
import com.example.ui.CoAuthorScreen
import com.example.ui.CoverStudioSheet
import com.example.ui.DashboardScreen
import com.example.ui.DictionarySheet
import com.example.ui.ExportSheet
import com.example.ui.InkwellViewModel
import com.example.ui.ModelPickerDialog
import com.example.ui.NovelEditorDialog
import com.example.ui.OutlineBuilderDialog
import com.example.ui.SettingsSheet
import com.example.ui.StoryHubScreen
import com.example.ui.WriteStudioScreen
import com.example.ui.theme.InkwellTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class InkwellDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    WRITE("Write", Icons.Rounded.EditNote, Icons.Outlined.EditNote),
    STORY("Story", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    CAST("Cast", Icons.Rounded.Groups, Icons.Outlined.Groups),
    COAUTHOR("Co-Author", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
            val localPrefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.LocalPrefs()
            )

            InkwellTheme(
                themePreset = localPrefs.themePreset,
                darkTheme = localPrefs.darkModeEnabled
            ) {
                InkwellRoot(prefsRepo = prefsRepo)
            }
        }
    }
}

@Composable
private fun InkwellRoot(prefsRepo: PreferencesRepository) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            InkwellWorkspace(uid = uid, prefsRepo = prefsRepo)
        }
    }
}

@Composable
private fun InkwellWorkspace(
    uid: String,
    prefsRepo: PreferencesRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: InkwellViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                InkwellViewModel(
                    uid = uid,
                    repo = InkwellRepository(context.applicationContext),
                    aiRepo = AiRepository(),
                    prefsRepo = prefsRepo
                )
            }
        }
    )

    val profile by vm.profile.collectAsStateWithLifecycle()
    val localPrefs by vm.localPrefs.collectAsStateWithLifecycle()
    val novels by vm.novels.collectAsStateWithLifecycle()
    val selectedNovelId by vm.selectedNovelId.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val activeChapterId by vm.activeChapterId.collectAsStateWithLifecycle()
    val characters by vm.characters.collectAsStateWithLifecycle()
    val relationships by vm.relationships.collectAsStateWithLifecycle()
    val bibleEntries by vm.bibleEntries.collectAsStateWithLifecycle()
    val timelineEvents by vm.timelineEvents.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val dictionaryHistory by vm.dictionaryHistory.collectAsStateWithLifecycle()

    val writingMode by vm.writingMode.collectAsStateWithLifecycle()
    val selectedModel by vm.selectedModel.collectAsStateWithLifecycle()
    val activePersona by vm.activePersona.collectAsStateWithLifecycle()
    val proseProposal by vm.proseProposal.collectAsStateWithLifecycle()
    val chatStreaming by vm.chatStreaming.collectAsStateWithLifecycle()
    val plotAuditState by vm.plotAuditState.collectAsStateWithLifecycle()
    val dictResult by vm.dictionaryResult.collectAsStateWithLifecycle()
    val dictLoading by vm.dictionaryLoading.collectAsStateWithLifecycle()
    val dictError by vm.dictionaryError.collectAsStateWithLifecycle()
    val outlinePreview by vm.outlineBundlePreview.collectAsStateWithLifecycle()
    val outlineGenerating by vm.outlineGenerating.collectAsStateWithLifecycle()
    val charDraftPreview by vm.characterDraftPreview.collectAsStateWithLifecycle()
    val charGenerating by vm.characterGenerating.collectAsStateWithLifecycle()
    val coverGenState by vm.coverGenState.collectAsStateWithLifecycle()
    val exportBusy by vm.exportBusy.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val errorMessage by vm.errorMessage.collectAsStateWithLifecycle()

    val activeNovel = novels.firstOrNull { it.id == selectedNovelId } ?: novels.firstOrNull()
    val activeChapter = chapters.firstOrNull { it.id == activeChapterId } ?: chapters.firstOrNull()

    var currentDest by remember { mutableStateOf(InkwellDestination.HOME) }
    var zenMode by remember { mutableStateOf(false) }

    // Modal sheets & dialogs state
    var showDictionary by remember { mutableStateOf(false) }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showOutlineBuilder by remember { mutableStateOf(false) }
    var showNovelDialog by remember { mutableStateOf(false) }
    var editingNovel by remember { mutableStateOf<Novel?>(null) }
    var showChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<Chapter?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.dismissError()
        }
    }

    // Back handling for secondary tabs and Zen mode
    BackHandler(enabled = zenMode || currentDest != InkwellDestination.HOME) {
        if (zenMode) zenMode = false
        else currentDest = InkwellDestination.HOME
    }

    val showChrome = !(currentDest == InkwellDestination.WRITE && zenMode)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        InkwellDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (dest != InkwellDestination.WRITE) zenMode = false
                                    currentDest = dest
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.5f))
                        InkwellDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (dest != InkwellDestination.WRITE) zenMode = false
                                    currentDest = dest
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentDest) {
                        InkwellDestination.HOME -> DashboardScreen(
                            novels = novels,
                            activeNovel = activeNovel,
                            chapters = chapters,
                            profile = profile,
                            todayWords = vm.todayWordsCount(),
                            syncing = syncing,
                            onSelectNovel = vm::selectNovel,
                            onOpenNewNovel = {
                                editingNovel = null
                                showNovelDialog = true
                            },
                            onEditNovel = { n ->
                                editingNovel = n
                                showNovelDialog = true
                            },
                            onContinueWriting = { chId ->
                                if (chId != null) vm.selectChapter(chId)
                                currentDest = InkwellDestination.WRITE
                            },
                            onOpenCoverStudio = {
                                vm.resetCoverState()
                                showCoverStudio = true
                            },
                            onOpenExport = { showExport = true },
                            onOpenDictionary = { showDictionary = true },
                            onOpenSettings = { showSettings = true },
                            onOpenOutlineBuilder = {
                                vm.dismissOutlinePreview()
                                showOutlineBuilder = true
                            },
                            onAddChapter = {
                                editingChapter = null
                                showChapterDialog = true
                            },
                            onEditChapter = { ch ->
                                editingChapter = ch
                                showChapterDialog = true
                            },
                            onMoveChapter = vm::moveChapter,
                            onDeleteChapter = vm::deleteChapter
                        )

                        InkwellDestination.WRITE -> WriteStudioScreen(
                            chapters = chapters,
                            activeChapter = activeChapter,
                            characters = characters,
                            writingMode = writingMode,
                            selectedModel = selectedModel,
                            proseProposal = proseProposal,
                            localPrefs = localPrefs,
                            zenMode = zenMode,
                            syncing = syncing,
                            onToggleZen = { zenMode = !zenMode },
                            onSelectChapter = vm::selectChapter,
                            onContentChange = vm::saveChapterContentDebounced,
                            onSaveNow = vm::saveChapterContentNow,
                            onSetWritingMode = vm::setWritingMode,
                            onOpenModelPicker = { showModelPicker = true },
                            onOpenDictionary = { showDictionary = true },
                            onGenerateProposal = vm::generateChapterProposal,
                            onCancelGeneration = vm::cancelProseGeneration,
                            onDismissProposal = vm::dismissProposal,
                            onAddChapter = {
                                editingChapter = null
                                showChapterDialog = true
                            }
                        )

                        InkwellDestination.STORY -> StoryHubScreen(
                            activeNovel = activeNovel,
                            bibleEntries = bibleEntries,
                            timelineEvents = timelineEvents,
                            chapters = chapters,
                            plotAuditState = plotAuditState,
                            onOpenOutlineBuilder = {
                                vm.dismissOutlinePreview()
                                showOutlineBuilder = true
                            },
                            onEditNovel = { n ->
                                editingNovel = n
                                showNovelDialog = true
                            },
                            onSaveBibleEntry = vm::saveBibleEntry,
                            onDeleteBibleEntry = vm::deleteBibleEntry,
                            onSaveTimelineEvent = vm::saveTimelineEvent,
                            onMoveTimelineEvent = vm::moveTimelineEvent,
                            onDeleteTimelineEvent = vm::deleteTimelineEvent,
                            onRunPlotAudit = vm::runPlotAudit,
                            onDismissPlotAudit = vm::dismissPlotAudit,
                            onJumpToChapter = { chId ->
                                vm.selectChapter(chId)
                                currentDest = InkwellDestination.WRITE
                            }
                        )

                        InkwellDestination.CAST -> CastScreen(
                            activeNovel = activeNovel,
                            characters = characters,
                            relationships = relationships,
                            characterDraftPreview = charDraftPreview,
                            characterGenerating = charGenerating,
                            onGenerateCharacter = vm::generateCharacterFromTraits,
                            onDismissCharacterDraft = vm::dismissCharacterDraft,
                            onSaveCharacter = vm::saveCharacter,
                            onUpdateNodePosition = vm::updateCharacterNodePosition,
                            onDeleteCharacter = vm::deleteCharacter,
                            onSaveRelationship = vm::saveRelationship,
                            onDeleteRelationship = vm::deleteRelationship
                        )

                        InkwellDestination.COAUTHOR -> CoAuthorScreen(
                            activeNovel = activeNovel,
                            messages = chatMessages,
                            streamingState = chatStreaming,
                            activePersona = activePersona,
                            selectedModel = selectedModel,
                            onSelectPersona = vm::setPersona,
                            onOpenModelPicker = { showModelPicker = true },
                            onSendMessage = vm::sendChatMessage,
                            onClearChat = vm::clearChat,
                            onOpenDictionary = { showDictionary = true },
                            onOpenCoverStudio = {
                                vm.resetCoverState()
                                showCoverStudio = true
                            },
                            onOpenExport = { showExport = true },
                            onOpenSettings = { showSettings = true }
                        )
                    }
                }
            }
        }
    }

    // --- Shared Modal Sheets & Dialogs ---
    if (showDictionary) {
        DictionarySheet(
            result = dictResult,
            loading = dictLoading,
            error = dictError,
            history = dictionaryHistory,
            onLookup = vm::lookupWord,
            onSelectHistory = vm::selectDictionaryHistoryItem,
            onDismiss = { showDictionary = false }
        )
    }

    if (showCoverStudio && activeNovel != null) {
        CoverStudioSheet(
            novel = activeNovel,
            coverGenState = coverGenState,
            onGenerateCover = { prompt -> vm.generateCoverArt(context, prompt) },
            onPickUploadedUri = { uri -> vm.importUploadedCover(context, uri) },
            onRemoveCover = vm::removeCover,
            onDismiss = { showCoverStudio = false }
        )
    }

    if (showExport && activeNovel != null) {
        ExportSheet(
            novel = activeNovel,
            chapters = chapters,
            busy = exportBusy,
            onShareExport = { format, ids, incCover, incSyn ->
                vm.exportForShare(context, format, ids, incCover, incSyn) { exported ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = format.mimeType
                        putExtra(Intent.EXTRA_STREAM, exported.contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${format.label} manuscript"))
                }
            },
            onSaveToDevice = { format, ids, incCover, incSyn, uri ->
                context.contentResolver.openOutputStream(uri)?.let { os ->
                    vm.exportToStream(format, ids, incCover, incSyn, os)
                }
            },
            onDismiss = { showExport = false }
        )
    }

    if (showSettings) {
        SettingsSheet(
            profile = profile,
            localPrefs = localPrefs,
            selectedModel = selectedModel,
            onSelectTheme = vm::setTheme,
            onToggleDarkMode = vm::setDarkMode,
            onSelectModel = vm::setAiModel,
            onChangeFontPrefs = vm::setEditorAppearance,
            onSetDailyGoal = vm::setDailyWordGoal,
            onSignOut = {
                showSettings = false
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showModelPicker) {
        ModelPickerDialog(
            selectedModel = selectedModel,
            onSelect = vm::setAiModel,
            onDismiss = { showModelPicker = false }
        )
    }

    if (showOutlineBuilder && activeNovel != null) {
        OutlineBuilderDialog(
            generating = outlineGenerating,
            preview = outlinePreview,
            onGenerate = vm::generateOutlineFromBeats,
            onApply = { bundle, replaceSyn ->
                vm.applyOutlineBundle(bundle, replaceSyn)
                showOutlineBuilder = false
            },
            onDismiss = {
                vm.dismissOutlinePreview()
                showOutlineBuilder = false
            }
        )
    }

    if (showNovelDialog) {
        NovelEditorDialog(
            initial = editingNovel,
            onDismiss = { showNovelDialog = false },
            onDelete = editingNovel?.let { n ->
                {
                    vm.deleteNovel(n.id)
                    showNovelDialog = false
                }
            },
            onSave = { title, genre, logline, synopsis, target, style, pov ->
                val cur = editingNovel
                if (cur == null) vm.createNovel(title, genre, logline, synopsis, target, style, pov)
                else vm.updateNovelDetails(cur.id, title, genre, logline, synopsis, target, style, pov)
                showNovelDialog = false
            }
        )
    }

    if (showChapterDialog) {
        ChapterEditorDialog(
            initial = editingChapter,
            onDismiss = { showChapterDialog = false },
            onSave = { title, act, summary, pov, status, targetWords ->
                val cur = editingChapter
                if (cur == null) vm.addChapter(title, act, summary, pov, targetWords)
                else vm.updateChapterMeta(cur.id, title, act, summary, pov, status, targetWords)
                showChapterDialog = false
            }
        )
    }
}
