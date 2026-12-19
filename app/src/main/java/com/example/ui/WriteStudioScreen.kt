package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiModelOption
import com.example.data.Chapter
import com.example.data.CharacterProfile
import com.example.data.GenerationState
import com.example.data.LocalPrefs
import com.example.data.WritingMode
import com.example.data.countWords
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily

private val STYLE_PRESETS = listOf(
    "Balanced Literary",
    "Atmospheric",
    "Fast-Paced",
    "Dialogue-Rich",
    "Poetic",
    "Suspenseful"
)

@Composable
fun WriteStudioScreen(
    chapters: List<Chapter>,
    activeChapter: Chapter?,
    characters: List<CharacterProfile>,
    writingMode: WritingMode,
    selectedModel: AiModelOption,
    proseProposal: GenerationState,
    localPrefs: LocalPrefs,
    zenMode: Boolean,
    syncing: Boolean,
    onToggleZen: () -> Unit,
    onSelectChapter: (String) -> Unit,
    onContentChange: (String, String) -> Unit,
    onSaveNow: (String, String) -> Unit,
    onSetWritingMode: (WritingMode) -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenDictionary: () -> Unit,
    onGenerateProposal: (direction: String, style: String, arcFocus: String) -> Unit,
    onCancelGeneration: () -> Unit,
    onDismissProposal: () -> Unit,
    onAddChapter: () -> Unit
) {
    if (activeChapter == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "No active chapter",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Create a chapter first to open the distraction-free writing studio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onAddChapter, shape = RoundedCornerShape(12.dp)) {
                    Text("Create Chapter")
                }
            }
        }
        return
    }

    var textBuffer by remember(activeChapter.id) { mutableStateOf(activeChapter.content) }
    LaunchedEffect(activeChapter.id) {
        textBuffer = activeChapter.content
    }

    var chapterMenuOpen by remember { mutableStateOf(false) }
    var deckExpanded by remember { mutableStateOf(true) }
    var directionInput by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(STYLE_PRESETS.first()) }
    var selectedArcChar by remember { mutableStateOf("") }
    var editingProposal by remember { mutableStateOf(false) }
    var editedProposalText by remember { mutableStateOf("") }

    val liveWords = remember(textBuffer) { countWords(textBuffer) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Editor Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (zenMode) 0.4f else 1f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .clickable { chapterMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = activeChapter.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$liveWords words · ${if (syncing) "Saving..." else "Saved"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (syncing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Rounded.UnfoldMore, "Switch chapter", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    DropdownMenu(
                        expanded = chapterMenuOpen,
                        onDismissRequest = { chapterMenuOpen = false }
                    ) {
                        chapters.forEach { ch ->
                            DropdownMenuItem(
                                text = { Text(ch.title) },
                                onClick = {
                                    onSaveNow(activeChapter.id, textBuffer)
                                    onSelectChapter(ch.id)
                                    chapterMenuOpen = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("+ New Chapter", color = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                chapterMenuOpen = false
                                onAddChapter()
                            }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!zenMode) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenModelPicker() }
                                .testTag("editor_model_pill")
                        ) {
                            Text(
                                text = selectedModel.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(onClick = onOpenDictionary, modifier = Modifier.testTag("editor_dictionary_button")) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, "Dictionary", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onToggleZen, modifier = Modifier.testTag("zen_focus_toggle")) {
                        Icon(
                            imageVector = if (zenMode) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (zenMode) "Exit distraction-free mode" else "Enter distraction-free mode",
                            tint = if (zenMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Distraction-Free Manuscript Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 660.dp)
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                if (!zenMode && activeChapter.summary.isNotBlank()) {
                    Text(
                        text = "BEAT: ${activeChapter.summary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                BasicTextField(
                    value = textBuffer,
                    onValueChange = { updated ->
                        textBuffer = updated
                        onContentChange(activeChapter.id, updated)
                    },
                    textStyle = TextStyle(
                        fontFamily = if (localPrefs.useSerifInEditor) LoraFontFamily else PlusJakartaSansFontFamily,
                        fontSize = (17f * localPrefs.editorFontScale).sp,
                        lineHeight = (29f * localPrefs.editorFontScale).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (zenMode) 560.dp else 280.dp)
                        .testTag("chapter_prose_editor"),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (textBuffer.isEmpty()) {
                                Text(
                                    text = "Begin your scene here, or unfold the Co-Writer deck below to draft from your direction...",
                                    style = TextStyle(
                                        fontFamily = LoraFontFamily,
                                        fontSize = (17f * localPrefs.editorFontScale).sp,
                                        lineHeight = (29f * localPrefs.editorFontScale).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    )
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                // Streaming / Ready AI Proposal Review Card (Author ALWAYS controls accept/override/deny!)
                AnimatedVisibility(visible = proseProposal !is GenerationState.Idle) {
                    Spacer(modifier = Modifier.height(16.dp))
                    ProposalReviewCard(
                        state = proseProposal,
                        editing = editingProposal,
                        editedText = editedProposalText,
                        onStartEdit = { raw ->
                            editedProposalText = raw
                            editingProposal = true
                        },
                        onEditedChange = { editedProposalText = it },
                        onAcceptInsert = { text ->
                            val separator = if (textBuffer.isBlank() || textBuffer.endsWith("\n\n")) "" else if (textBuffer.endsWith("\n")) "\n" else "\n\n"
                            val updated = "$textBuffer$separator$text"
                            textBuffer = updated
                            onSaveNow(activeChapter.id, updated)
                            editingProposal = false
                            onDismissProposal()
                        },
                        onReplaceDraft = { text ->
                            textBuffer = text
                            onSaveNow(activeChapter.id, text)
                            editingProposal = false
                            onDismissProposal()
                        },
                        onRegenerate = {
                            editingProposal = false
                            onGenerateProposal(directionInput, selectedStyle, selectedArcChar)
                        },
                        onDeny = {
                            editingProposal = false
                            onCancelGeneration()
                            onDismissProposal()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Collapsible Co-Writer Control Deck (hidden in Zen Focus mode!)
        if (!zenMode) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 0.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deckExpanded = !deckExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Co-Writer · ${writingMode.label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (deckExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = "Toggle co-writer deck",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = deckExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 3-Mode Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WritingMode.entries.forEach { mode ->
                                    val selected = mode == writingMode
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetWritingMode(mode) },
                                        label = { Text(mode.label, maxLines = 1) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("writing_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }

                            if (writingMode != WritingMode.SOLO) {
                                // Style & Character Arc Chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    STYLE_PRESETS.forEach { style ->
                                        FilterChip(
                                            selected = selectedStyle == style,
                                            onClick = { selectedStyle = style },
                                            label = { Text(style, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    characters.take(6).forEach { char ->
                                        FilterChip(
                                            selected = selectedArcChar == char.name,
                                            onClick = {
                                                selectedArcChar = if (selectedArcChar == char.name) "" else char.name
                                            },
                                            label = { Text("Arc: ${char.name}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                if (writingMode == WritingMode.GUIDED) {
                                    OutlinedTextField(
                                        value = directionInput,
                                        onValueChange = { directionInput = it },
                                        placeholder = {
                                            Text("Tell your co-author what happens next...", style = MaterialTheme.typography.bodySmall)
                                        },
                                        singleLine = false,
                                        maxLines = 3,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("guided_direction_input")
                                    )
                                }

                                val isBusy = proseProposal is GenerationState.Loading || proseProposal is GenerationState.Streaming
                                Button(
                                    onClick = {
                                        if (isBusy) {
                                            onCancelGeneration()
                                        } else {
                                            onGenerateProposal(directionInput, selectedStyle, selectedArcChar)
                                        }
                                    },
                                    enabled = isBusy || writingMode == WritingMode.AUTO_CONTINUE || directionInput.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("generate_passage_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Stop Streaming")
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (writingMode == WritingMode.GUIDED) "Draft Next Paragraphs"
                                            else "Auto-Continue Scene"
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Solo mode active — pure writing, zero AI suggestions. Tap Guided or Continue whenever you want a hand.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProposalReviewCard(
    state: GenerationState,
    editing: Boolean,
    editedText: String,
    onStartEdit: (String) -> Unit,
    onEditedChange: (String) -> Unit,
    onAcceptInsert: (String) -> Unit,
    onReplaceDraft: (String) -> Unit,
    onRegenerate: () -> Unit,
    onDeny: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_proposal_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state) {
                GenerationState.Loading -> {
                    Text(
                        text = "Drafting proposal...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is GenerationState.Streaming -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STREAMING · ${state.modelLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFontFamily, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is GenerationState.Ready -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PROPOSAL · ${state.modelLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = { if (!editing) onStartEdit(state.text) else onStartEdit(editedText) }) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (editing) "Editing" else "Tweak")
                        }
                    }

                    if (editing) {
                        OutlinedTextField(
                            value = editedText,
                            onValueChange = onEditedChange,
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 4,
                            maxLines = 12,
                            textStyle = TextStyle(fontFamily = LoraFontFamily, fontSize = 15.sp, lineHeight = 23.sp)
                        )
                    } else {
                        Text(
                            text = state.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFontFamily, lineHeight = 24.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val finalText = if (editing) editedText else state.text

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAcceptInsert(finalText) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("accept_proposal_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Accept", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onDeny,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("deny_proposal_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Deny")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onRegenerate) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate")
                        }
                        TextButton(onClick = { onReplaceDraft(finalText) }) {
                            Text("Replace Chapter Draft")
                        }
                    }
                }
                is GenerationState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRegenerate) { Text("Retry") }
                        TextButton(onClick = onDeny) { Text("Dismiss") }
                    }
                }
                GenerationState.Idle -> {}
            }
        }
    }
}
