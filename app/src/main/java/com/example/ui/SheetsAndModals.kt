package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AiModelOption
import com.example.data.Chapter
import com.example.data.ChapterStatus
import com.example.data.DictionaryEntryRecord
import com.example.data.ExportFormat
import com.example.data.GeneratedOutlineBundle
import com.example.data.LocalPrefs
import com.example.data.Novel
import com.example.data.ThemePreset
import com.example.data.UserProfile
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import java.io.File
import kotlin.math.roundToInt

// --- 1. Built-In Dictionary & Thesaurus Sheet ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionarySheet(
    result: DictionaryEntryRecord?,
    loading: Boolean,
    error: String?,
    history: List<DictionaryEntryRecord>,
    onLookup: (String) -> Unit,
    onSelectHistory: (DictionaryEntryRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Dictionary & Thesaurus",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Look up a word, mood, or idiom...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dictionary_search_input")
                )
                Button(
                    onClick = { onLookup(query) },
                    enabled = query.isNotBlank() && !loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("dictionary_lookup_button")
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Icon(Icons.Rounded.Search, "Look up word")
                }
            }

            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (result != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = result.word,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = result.partOfSpeech,
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(result.definition, style = MaterialTheme.typography.bodyMedium)
                        if (result.usageExample.isNotBlank()) {
                            Text(
                                text = "\"${result.usageExample}\"",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraFontFamily, fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (result.synonyms.isNotEmpty()) {
                            Text("SYNONYMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(result.synonyms.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                        if (result.antonyms.isNotEmpty()) {
                            Text("ANTONYMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(result.antonyms.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                        if (result.literaryTip.isNotBlank()) {
                            Text(
                                text = "Craft note: ${result.literaryTip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                Text("RECENT LOOKUPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    history.take(12).forEach { item ->
                        FilterChip(
                            selected = result?.word.equals(item.word, ignoreCase = true),
                            onClick = { onSelectHistory(item) },
                            label = { Text(item.word) }
                        )
                    }
                }
            }
        }
    }
}

// --- 2. Novel Cover Studio Sheet (AI Generation OR Zero-Permission Photo Picker) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverStudioSheet(
    novel: Novel,
    coverGenState: ImageGenState,
    onGenerateCover: (String) -> Unit,
    onPickUploadedUri: (android.net.Uri) -> Unit,
    onRemoveCover: () -> Unit,
    onDismiss: () -> Unit
) {
    var prompt by remember(novel.id) {
        mutableStateOf(
            novel.coverPrompt?.takeIf { it.isNotBlank() }
                ?: "A moody atmospheric book cover for a ${novel.genre.ifBlank { "literary" }} novel titled \"${novel.title}\". ${novel.logline}"
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickUploadedUri(uri)
    }

    val activeCoverFile = remember(novel.coverLocalPath, coverGenState) {
        val path = (coverGenState as? ImageGenState.Success)?.localPath ?: novel.coverLocalPath
        path?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Cover Studio",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )

            Box(
                modifier = Modifier
                    .width(168.dp)
                    .height(236.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (activeCoverFile != null) {
                    AsyncImage(
                        model = activeCoverFile,
                        contentDescription = "Novel cover preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_default_cover_1797685561207),
                        contentDescription = "Default novel cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (coverGenState is ImageGenState.Loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text("Painting cover...", style = MaterialTheme.typography.labelSmall)
                            Text("May take 30–60s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (coverGenState is ImageGenState.Error) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = coverGenState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("AI Cover Art Prompt") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onGenerateCover(prompt) },
                enabled = coverGenState !is ImageGenState.Loading && prompt.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_cover_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate AI Cover")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_cover_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Image")
                }
                if (!novel.coverLocalPath.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onRemoveCover,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, "Reset cover", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

// --- 3. Multi-Format Export Sheet (EPUB, PDF, DOCX) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    novel: Novel,
    chapters: List<Chapter>,
    busy: Boolean,
    onShareExport: (ExportFormat, Set<String>, Boolean, Boolean) -> Unit,
    onSaveToDevice: (ExportFormat, Set<String>, Boolean, Boolean, android.net.Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var format by remember { mutableStateOf(ExportFormat.EPUB) }
    var includeCover by remember { mutableStateOf(true) }
    var includeSynopsis by remember { mutableStateOf(true) }
    val selectedIds = remember(chapters.map { it.id }) {
        mutableStateListOf<String>().apply { addAll(chapters.map { it.id }) }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(format.mimeType)
    ) { uri ->
        if (uri != null) {
            onSaveToDevice(format, selectedIds.toSet(), includeCover, includeSynopsis, uri)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Export Manuscript",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${novel.title} · ${selectedIds.size} of ${chapters.size} chapters selected",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { f ->
                    FilterChip(
                        selected = format == f,
                        onClick = { format = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("export_format_${f.name.lowercase()}")
                    )
                }
            }
            Text(format.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Cover Page", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = includeCover, onCheckedChange = { includeCover = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Synopsis", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = includeSynopsis, onCheckedChange = { includeSynopsis = it })
            }

            if (chapters.isNotEmpty()) {
                Text("CHAPTERS TO INCLUDE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                chapters.forEach { ch ->
                    val checked = ch.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(ch.id) else selectedIds.add(ch.id)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = {
                            if (it && ch.id !in selectedIds) selectedIds.add(ch.id)
                            else if (!it) selectedIds.remove(ch.id)
                        })
                        Text(ch.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${ch.wordCount}w", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val safe = novel.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "novel" }
                        saveLauncher.launch("$safe.${format.extension}")
                    },
                    enabled = !busy && chapters.isNotEmpty() && selectedIds.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("export_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save ${format.label}")
                    }
                }
                OutlinedButton(
                    onClick = { onShareExport(format, selectedIds.toSet(), includeCover, includeSynopsis) },
                    enabled = !busy && chapters.isNotEmpty() && selectedIds.isNotEmpty(),
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, "Share exported file", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

// --- 4. Settings, Custom Themes, Editor Typography & Sync Sheet ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    profile: UserProfile?,
    localPrefs: LocalPrefs,
    selectedModel: AiModelOption,
    onSelectTheme: (ThemePreset, Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onChangeFontPrefs: (Float, Boolean) -> Unit,
    onSetDailyGoal: (Long) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var goalText by remember(profile?.dailyWordGoal) {
        mutableStateOf((profile?.dailyWordGoal ?: 1000L).toString())
    }
    var fontScale by remember(localPrefs.editorFontScale) { mutableFloatStateOf(localPrefs.editorFontScale) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Studio Settings",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Sync Status Card
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.CloudDone, null, tint = MaterialTheme.colorScheme.tertiary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName?.ifBlank { "Signed in Author" } ?: "Signed in Author", style = MaterialTheme.typography.titleSmall)
                        Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("SYNCED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }

            // Dark Mode Toggle
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                        Text("Comfortable late-night writing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = localPrefs.darkModeEnabled, onCheckedChange = onToggleDarkMode)
            }

            // Theme Presets
            Text("CUSTOM THEMES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            ThemePreset.entries.forEach { preset ->
                val active = localPrefs.themePreset == preset
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectTheme(preset, preset.defaultDark) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall)
                            Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (active) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // AI Model Selector
            Text("DEFAULT AI MODEL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            AiModelOption.entries.forEach { opt ->
                val active = selectedModel == opt
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectModel(opt) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${opt.displayName}  ·  ${opt.badge}", style = MaterialTheme.typography.titleSmall)
                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (active) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Editor Typography
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Use Serif Font in Editor", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = localPrefs.useSerifInEditor, onCheckedChange = { onChangeFontPrefs(fontScale, it) })
            }
            Column {
                Text("Editor Text Size: ${(fontScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = fontScale,
                    onValueChange = {
                        fontScale = it
                        onChangeFontPrefs(it, localPrefs.useSerifInEditor)
                    },
                    valueRange = 0.85f..1.35f
                )
            }

            // Daily Word Goal
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Daily Word Goal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { goalText.toLongOrNull()?.let { onSetDailyGoal(it) } },
                    enabled = (goalText.toLongOrNull() ?: 0L) >= 50L
                ) { Text("Update") }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

// --- 5. AI Model Picker Dialog ---
@Composable
fun ModelPickerDialog(
    selectedModel: AiModelOption,
    onSelect: (AiModelOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose AI Model") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiModelOption.entries.forEach { opt ->
                    val active = opt == selectedModel
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(opt)
                                onDismiss()
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(opt.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(opt.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// --- 6. Build Outline & Novel Bible from Plot Beats Dialog ---
@Composable
fun OutlineBuilderDialog(
    generating: Boolean,
    preview: GeneratedOutlineBundle?,
    onGenerate: (plotBeats: String, chapterCount: Int) -> Unit,
    onApply: (GeneratedOutlineBundle, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var plotBeats by remember { mutableStateOf("") }
    var chapterCount by remember { mutableFloatStateOf(5f) }
    var replaceSynopsis by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { if (!generating) onDismiss() },
        title = { Text(if (preview == null) "Build Outline & Bible" else "Review Generated Blueprint") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (preview == null) {
                    Text(
                        "Paste your rough plot points, story beats, or ending ideas. Inkwell will propose a synopsis, chapters, novel bible, and timeline for you to approve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = plotBeats,
                        onValueChange = { plotBeats = it },
                        label = { Text("Plot Points & Story Beats") },
                        placeholder = { Text("e.g., A reluctant archivist finds a burning map under the harbor, discovers her mentor erased a city, and must restore the tide bell before winter...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Chapters to outline: ${chapterCount.roundToInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = chapterCount, onValueChange = { chapterCount = it }, valueRange = 3f..8f, steps = 4)
                    if (generating) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Crafting blueprint...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = replaceSynopsis, onCheckedChange = { replaceSynopsis = it })
                        Text("Update main synopsis", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(preview.synopsis.take(260) + if (preview.synopsis.length > 260) "..." else "", style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraFontFamily))
                    Text("${preview.chapters.size} Chapters · ${preview.bibleEntries.size} Bible Entries · ${preview.timelineEvents.size} Timeline Events", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    preview.chapters.forEach { ch ->
                        Text("• Act ${ch.actNumber}: ${ch.title}", style = MaterialTheme.typography.bodySmall)
                    }
                    preview.bibleEntries.forEach { b ->
                        Text("• [${b.category.label}] ${b.title}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            if (preview == null) {
                Button(
                    onClick = { onGenerate(plotBeats, chapterCount.roundToInt()) },
                    enabled = !generating && plotBeats.isNotBlank()
                ) { Text("Generate") }
            } else {
                Button(onClick = { onApply(preview, replaceSynopsis) }) { Text("Accept & Add") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !generating) { Text(if (preview == null) "Cancel" else "Discard") }
        }
    )
}

// --- 7. Novel Create / Edit Dialog ---
@Composable
fun NovelEditorDialog(
    initial: Novel?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (title: String, genre: String, logline: String, synopsis: String, targetWords: Long, style: String, pov: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var genre by remember { mutableStateOf(initial?.genre.orEmpty()) }
    var logline by remember { mutableStateOf(initial?.logline.orEmpty()) }
    var synopsis by remember { mutableStateOf(initial?.synopsis.orEmpty()) }
    var target by remember { mutableStateOf((initial?.targetWordCount ?: 70000L).toString()) }
    var style by remember { mutableStateOf(initial?.writingStyle ?: "Balanced Literary") }
    var pov by remember { mutableStateOf(initial?.povStyle ?: "Third Person Limited") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Novel" else "Edit Novel Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, placeholder = { Text("Fantasy, Mystery, Romance...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = logline, onValueChange = { logline = it }, label = { Text("Logline (1-sentence hook)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = synopsis, onValueChange = { synopsis = it }, label = { Text("Main Synopsis") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("Target Word Count") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pov, onValueChange = { pov = it }, label = { Text("POV Style") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = style, onValueChange = { style = it }, label = { Text("Writing Style") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, genre, logline, synopsis, target.toLongOrNull() ?: 70000L, style, pov) },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// --- 8. Chapter Create / Edit Dialog ---
@Composable
fun ChapterEditorDialog(
    initial: Chapter?,
    onDismiss: () -> Unit,
    onSave: (title: String, act: Long, summary: String, pov: String, status: ChapterStatus, targetWords: Long) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var act by remember { mutableStateOf(initial?.actNumber ?: 1L) }
    var summary by remember { mutableStateOf(initial?.summary.orEmpty()) }
    var pov by remember { mutableStateOf(initial?.povCharacterName.orEmpty()) }
    var status by remember { mutableStateOf(ChapterStatus.fromRaw(initial?.status)) }
    var targetWords by remember { mutableStateOf((initial?.targetWords ?: 2500L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Chapter Outline" else "Edit Chapter Outline") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Chapter Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1L..3L).forEach { a ->
                        FilterChip(selected = act == a, onClick = { act = a }, label = { Text("Act $a") })
                    }
                }
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Chapter Beat Summary") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pov, onValueChange = { pov = it }, label = { Text("POV Character") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChapterStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                OutlinedTextField(value = targetWords, onValueChange = { targetWords = it.filter { c -> c.isDigit() }.take(5) }, label = { Text("Target Words") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, act, summary, pov, status, targetWords.toLongOrNull() ?: 2500L) },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
