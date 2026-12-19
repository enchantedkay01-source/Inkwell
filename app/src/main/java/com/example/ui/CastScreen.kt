package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.CharacterDraft
import com.example.data.CharacterProfile
import com.example.data.CharacterRelationship
import com.example.data.Novel
import com.example.data.RelationType
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.RelationAllyColor
import com.example.ui.theme.RelationFamilyColor
import com.example.ui.theme.RelationMentorColor
import com.example.ui.theme.RelationOtherColor
import com.example.ui.theme.RelationRivalColor
import com.example.ui.theme.RelationRomanceColor
import com.example.ui.theme.RelationSecretColor
import kotlin.math.roundToInt

private val CHAR_ACCENTS = listOf("#E6A954", "#7EA89A", "#D97D75", "#7FA6DC", "#A78ED8", "#E08FB2")

private fun parseAccent(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFFE6A954)
}

private fun relationColor(type: RelationType): Color = when (type) {
    RelationType.ALLY -> RelationAllyColor
    RelationType.RIVAL -> RelationRivalColor
    RelationType.ROMANCE -> RelationRomanceColor
    RelationType.FAMILY -> RelationFamilyColor
    RelationType.MENTOR -> RelationMentorColor
    RelationType.SECRET -> RelationSecretColor
    RelationType.OTHER -> RelationOtherColor
}

@Composable
fun CastScreen(
    activeNovel: Novel?,
    characters: List<CharacterProfile>,
    relationships: List<CharacterRelationship>,
    characterDraftPreview: CharacterDraft?,
    characterGenerating: Boolean,
    onGenerateCharacter: (nameHint: String, roleHint: String, traitsPrompt: String) -> Unit,
    onDismissCharacterDraft: () -> Unit,
    onSaveCharacter: (id: String?, name: String, role: String, tagline: String, appearance: String, traits: String, motivations: String, flaws: String, backstory: String, voice: String, arc: String, accentHex: String) -> Unit,
    onUpdateNodePosition: (characterId: String, x: Double, y: Double) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onSaveRelationship: (id: String?, sourceId: String, targetId: String, label: String, type: RelationType, strength: Long, notes: String) -> Unit,
    onDeleteRelationship: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Roster, 1=Relationship Map
    var editingChar by remember { mutableStateOf<CharacterProfile?>(null) }
    var showCharDialog by remember { mutableStateOf(false) }
    var showAiCharDialog by remember { mutableStateOf(false) }

    var editingRel by remember { mutableStateOf<CharacterRelationship?>(null) }
    var showRelDialog by remember { mutableStateOf(false) }

    // Automatically open editor when AI generates a character draft
    LaunchedEffect(characterDraftPreview) {
        if (characterDraftPreview != null) {
            editingChar = CharacterProfile(
                name = characterDraftPreview.name,
                role = characterDraftPreview.role,
                tagline = characterDraftPreview.tagline,
                appearance = characterDraftPreview.appearance,
                personalityTraits = characterDraftPreview.personalityTraits,
                motivations = characterDraftPreview.motivations,
                flaws = characterDraftPreview.flaws,
                backstory = characterDraftPreview.backstory,
                voiceNotes = characterDraftPreview.voiceNotes,
                arcSummary = characterDraftPreview.arcSummary,
                accentHex = CHAR_ACCENTS[characters.size % CHAR_ACCENTS.size]
            )
            showAiCharDialog = false
            showCharDialog = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cast",
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showAiCharDialog = true },
                    enabled = activeNovel != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("ai_character_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Builder")
                }
                Button(
                    onClick = {
                        editingChar = null
                        onDismissCharacterDraft()
                        showCharDialog = true
                    },
                    enabled = activeNovel != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_character_button")
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val tabs = listOf("Characters (${characters.size})", "Relationship Map")
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                    modifier = Modifier.testTag("cast_tab_$idx")
                ) {
                    Text(title, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeNovel == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Select or create a novel to build your cast.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        when (selectedTab) {
            0 -> {
                // Characters List
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (characters.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Rounded.Hub, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("No characters yet", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Add your protagonist, rival, or allies manually—or describe personality traits and let AI build a full character sheet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(characters, key = { it.id }) { char ->
                            CharacterCard(
                                character = char,
                                relationCount = relationships.count { it.sourceCharacterId == char.id || it.targetCharacterId == char.id },
                                onEdit = {
                                    editingChar = char
                                    onDismissCharacterDraft()
                                    showCharDialog = true
                                },
                                onDelete = { onDeleteCharacter(char.id) },
                                modifier = Modifier.widthIn(max = 720.dp)
                            )
                        }
                    }
                }
            }

            1 -> {
                // Interactive Relationship Map Canvas
                RelationshipMapView(
                    characters = characters,
                    relationships = relationships,
                    onNodePositionCommit = onUpdateNodePosition,
                    onAddRelationship = {
                        editingRel = null
                        showRelDialog = true
                    },
                    onEditRelationship = { rel ->
                        editingRel = rel
                        showRelDialog = true
                    },
                    onTapCharacter = { char ->
                        editingChar = char
                        onDismissCharacterDraft()
                        showCharDialog = true
                    }
                )
            }
        }
    }

    if (showAiCharDialog) {
        AiCharacterBuilderDialog(
            generating = characterGenerating,
            onDismiss = { showAiCharDialog = false },
            onGenerate = onGenerateCharacter
        )
    }

    if (showCharDialog) {
        CharacterEditorDialog(
            initial = editingChar,
            isNewAiDraft = characterDraftPreview != null,
            onDismiss = {
                showCharDialog = false
                onDismissCharacterDraft()
            },
            onSave = { name, role, tagline, appearance, traits, motivations, flaws, backstory, voice, arc, hex ->
                val idToUpdate = if (characterDraftPreview != null) null else editingChar?.id
                onSaveCharacter(idToUpdate, name, role, tagline, appearance, traits, motivations, flaws, backstory, voice, arc, hex)
                showCharDialog = false
            }
        )
    }

    if (showRelDialog) {
        RelationshipEditorDialog(
            characters = characters,
            initial = editingRel,
            onDismiss = { showRelDialog = false },
            onDelete = editingRel?.let { rel ->
                {
                    onDeleteRelationship(rel.id)
                    showRelDialog = false
                }
            },
            onSave = { src, dst, label, type, strength, notes ->
                onSaveRelationship(editingRel?.id, src, dst, label, type, strength, notes)
                showRelDialog = false
            }
        )
    }
}

@Composable
private fun CharacterCard(
    character: CharacterProfile,
    relationCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseAccent(character.accentHex)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = character.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = PlayfairDisplayFontFamily),
                        color = accent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = character.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${character.role}  ·  $relationCount links",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "Edit character", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, "Delete character", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }

            if (character.tagline.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = character.tagline,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFontFamily),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (character.personalityTraits.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Traits: ${character.personalityTraits}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (character.arcSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Arc: ${character.arcSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RelationshipMapView(
    characters: List<CharacterProfile>,
    relationships: List<CharacterRelationship>,
    onNodePositionCommit: (String, Double, Double) -> Unit,
    onAddRelationship: () -> Unit,
    onEditRelationship: (CharacterRelationship) -> Unit,
    onTapCharacter: (CharacterProfile) -> Unit
) {
    val nodePositions = remember(characters.map { it.id }) {
        mutableStateMapOf<String, Offset>().apply {
            characters.forEach { put(it.id, Offset(it.posX.toFloat(), it.posY.toFloat())) }
        }
    }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Drag nodes to arrange · Pinch to zoom",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onAddRelationship,
                enabled = characters.size >= 2,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_relationship_button")
            ) {
                Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Link")
            }
        }

        // Legend row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RelationType.entries.forEach { rt ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(relationColor(rt))
                    )
                    Text(rt.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Canvas Box
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        zoomScale = (zoomScale * zoom).coerceIn(0.6f, 2.0f)
                        panOffset += pan
                    }
                }
        ) {
            if (characters.isEmpty()) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "Add at least two characters to map their relationships.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Draw subtle graph grid & relationship lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridStep = 64f * zoomScale
                        if (gridStep > 16f) {
                            var x = panOffset.x % gridStep
                            while (x < size.width) {
                                drawLine(outlineColor.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                x += gridStep
                            }
                            var y = panOffset.y % gridStep
                            while (y < size.height) {
                                drawLine(outlineColor.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += gridStep
                            }
                        }

                        relationships.forEach { rel ->
                            val p1 = nodePositions[rel.sourceCharacterId] ?: return@forEach
                            val p2 = nodePositions[rel.targetCharacterId] ?: return@forEach
                            val s1 = Offset(p1.x * zoomScale + panOffset.x, p1.y * zoomScale + panOffset.y)
                            val s2 = Offset(p2.x * zoomScale + panOffset.x, p2.y * zoomScale + panOffset.y)
                            val type = RelationType.fromRaw(rel.relationType)
                            val strokeW = (2f + rel.strength.toFloat() * 0.9f) * zoomScale
                            drawLine(
                                color = relationColor(type).copy(alpha = 0.85f),
                                start = s1,
                                end = s2,
                                strokeWidth = strokeW
                            )
                        }
                    }

                    // Edge label pills (tappable to edit)
                    relationships.forEach { rel ->
                        val p1 = nodePositions[rel.sourceCharacterId] ?: return@forEach
                        val p2 = nodePositions[rel.targetCharacterId] ?: return@forEach
                        val midX = ((p1.x + p2.x) / 2f) * zoomScale + panOffset.x
                        val midY = ((p1.y + p2.y) / 2f) * zoomScale + panOffset.y
                        val type = RelationType.fromRaw(rel.relationType)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                            modifier = Modifier
                                .offset { IntOffset((midX - 42f).roundToInt(), (midY - 14f).roundToInt()) }
                                .clickable { onEditRelationship(rel) }
                        ) {
                            Text(
                                text = rel.label.ifBlank { type.label },
                                style = MaterialTheme.typography.labelSmall,
                                color = relationColor(type),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }

                    // Draggable character nodes
                    characters.forEach { char ->
                        val pos = nodePositions[char.id] ?: Offset(char.posX.toFloat(), char.posY.toFloat())
                        val screenX = pos.x * zoomScale + panOffset.x
                        val screenY = pos.y * zoomScale + panOffset.y
                        val accent = parseAccent(char.accentHex)

                        Box(
                            modifier = Modifier
                                .offset { IntOffset((screenX - 44.dp.toPx()).roundToInt(), (screenY - 34.dp.toPx()).roundToInt()) }
                                .pointerInput(char.id, zoomScale) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val cur = nodePositions[char.id] ?: Offset.Zero
                                            nodePositions[char.id] = Offset(
                                                (cur.x + dragAmount.x / zoomScale).coerceIn(30f, 1800f),
                                                (cur.y + dragAmount.y / zoomScale).coerceIn(30f, 1800f)
                                            )
                                        },
                                        onDragEnd = {
                                            val finalPos = nodePositions[char.id] ?: return@detectDragGestures
                                            onNodePositionCommit(char.id, finalPos.x.toDouble(), finalPos.y.toDouble())
                                        }
                                    )
                                }
                                .clickable { onTapCharacter(char) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawCircle(color = accent, style = Stroke(width = 3.dp.toPx()))
                                    }
                                    Text(
                                        text = char.name.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = char.name.take(14),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCharacterBuilderDialog(
    generating: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String, String, String) -> Unit
) {
    var nameHint by remember { mutableStateOf("") }
    var roleHint by remember { mutableStateOf("Protagonist") }
    var traits by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!generating) onDismiss() },
        title = { Text("Build Character with AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Share a few traits or a spark of an idea. You'll review and edit every generated detail before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = nameHint, onValueChange = { nameHint = it }, label = { Text("Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Protagonist", "Antagonist", "Deuteragonist", "Mentor", "Supporting").forEach { r ->
                        FilterChip(selected = roleHint == r, onClick = { roleHint = r }, label = { Text(r) })
                    }
                }
                OutlinedTextField(
                    value = traits,
                    onValueChange = { traits = it },
                    label = { Text("Personality traits & concept") },
                    placeholder = { Text("e.g., fiercely loyal cartographer hiding a forgery secret, dry humor, hates deep water") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                if (generating) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Shaping character details...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(nameHint, roleHint, traits) },
                enabled = !generating && traits.isNotBlank()
            ) {
                Text("Generate")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !generating) { Text("Cancel") } }
    )
}

@Composable
private fun CharacterEditorDialog(
    initial: CharacterProfile?,
    isNewAiDraft: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var role by remember { mutableStateOf(initial?.role ?: "Supporting") }
    var tagline by remember { mutableStateOf(initial?.tagline.orEmpty()) }
    var appearance by remember { mutableStateOf(initial?.appearance.orEmpty()) }
    var traits by remember { mutableStateOf(initial?.personalityTraits.orEmpty()) }
    var motivations by remember { mutableStateOf(initial?.motivations.orEmpty()) }
    var flaws by remember { mutableStateOf(initial?.flaws.orEmpty()) }
    var backstory by remember { mutableStateOf(initial?.backstory.orEmpty()) }
    var voice by remember { mutableStateOf(initial?.voiceNotes.orEmpty()) }
    var arc by remember { mutableStateOf(initial?.arcSummary.orEmpty()) }
    var accentHex by remember { mutableStateOf(initial?.accentHex ?: CHAR_ACCENTS.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNewAiDraft) "Review AI Character Draft" else if (initial == null) "New Character" else "Edit Character") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Role") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    CHAR_ACCENTS.forEach { hex ->
                        val isSelected = accentHex.equals(hex, ignoreCase = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parseAccent(hex))
                                .then(
                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { accentHex = hex }
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected accent color $hex",
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = traits, onValueChange = { traits = it }, label = { Text("Personality Traits") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = appearance, onValueChange = { appearance = it }, label = { Text("Appearance") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = motivations, onValueChange = { motivations = it }, label = { Text("Motivations") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = flaws, onValueChange = { flaws = it }, label = { Text("Flaws & Fears") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = voice, onValueChange = { voice = it }, label = { Text("Voice & Dialogue Notes") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = arc, onValueChange = { arc = it }, label = { Text("Character Arc") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = backstory, onValueChange = { backstory = it }, label = { Text("Backstory") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, role, tagline, appearance, traits, motivations, flaws, backstory, voice, arc, accentHex) },
                enabled = name.isNotBlank()
            ) {
                Text(if (isNewAiDraft) "Accept & Save" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Discard") } }
    )
}

@Composable
private fun RelationshipEditorDialog(
    characters: List<CharacterProfile>,
    initial: CharacterRelationship?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (String, String, String, RelationType, Long, String) -> Unit
) {
    var srcId by remember { mutableStateOf(initial?.sourceCharacterId ?: characters.firstOrNull()?.id.orEmpty()) }
    var dstId by remember { mutableStateOf(initial?.targetCharacterId ?: characters.getOrNull(1)?.id.orEmpty()) }
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var type by remember { mutableStateOf(RelationType.fromRaw(initial?.relationType)) }
    var strength by remember { mutableFloatStateOf((initial?.strength ?: 3L).toFloat()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Link Characters" else "Edit Relationship") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("From:", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    characters.forEach { c ->
                        FilterChip(selected = srcId == c.id, onClick = { srcId = c.id }, label = { Text(c.name) })
                    }
                }
                Text("To:", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    characters.forEach { c ->
                        FilterChip(selected = dstId == c.id, onClick = { dstId = c.id }, label = { Text(c.name) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelationType.entries.forEach { rt ->
                        FilterChip(selected = type == rt, onClick = { type = rt }, label = { Text(rt.label) })
                    }
                }
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (e.g. Estranged Sisters)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Bond Intensity: ${strength.roundToInt()}/5", style = MaterialTheme.typography.labelSmall)
                Slider(value = strength, onValueChange = { strength = it }, valueRange = 1f..5f, steps = 3)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Tension") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(srcId, dstId, label, type, strength.roundToInt().toLong(), notes) },
                enabled = srcId.isNotBlank() && dstId.isNotBlank() && srcId != dstId
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
