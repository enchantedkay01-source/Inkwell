package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BibleCategory
import com.example.data.BibleEntry
import com.example.data.Chapter
import com.example.data.GenerationState
import com.example.data.Novel
import com.example.data.TimelineEvent
import com.example.data.TimelineStatus
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily

@Composable
fun StoryHubScreen(
    activeNovel: Novel?,
    bibleEntries: List<BibleEntry>,
    timelineEvents: List<TimelineEvent>,
    chapters: List<Chapter>,
    plotAuditState: GenerationState,
    onOpenOutlineBuilder: () -> Unit,
    onEditNovel: (Novel) -> Unit,
    onSaveBibleEntry: (id: String?, category: BibleCategory, title: String, summary: String, details: String, tagsRaw: String) -> Unit,
    onDeleteBibleEntry: (String) -> Unit,
    onSaveTimelineEvent: (id: String?, title: String, dateLabel: String, act: Long, description: String, chapterId: String?, charsRaw: String, status: TimelineStatus) -> Unit,
    onMoveTimelineEvent: (String, Boolean) -> Unit,
    onDeleteTimelineEvent: (String) -> Unit,
    onRunPlotAudit: () -> Unit,
    onDismissPlotAudit: () -> Unit,
    onJumpToChapter: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Bible, 1=Timeline, 2=Synopsis
    var selectedBibleCategory by remember { mutableStateOf<BibleCategory?>(null) }
    var selectedActFilter by remember { mutableStateOf<Long?>(null) }

    var editingBibleEntry by remember { mutableStateOf<BibleEntry?>(null) }
    var showBibleDialog by remember { mutableStateOf(false) }

    var editingEvent by remember { mutableStateOf<TimelineEvent?>(null) }
    var showTimelineDialog by remember { mutableStateOf(false) }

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
                text = "Story World",
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = onOpenOutlineBuilder,
                enabled = activeNovel != null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("story_build_from_beats_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("From Beats")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val tabs = listOf("Novel Bible", "Timeline", "Synopsis")
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                SegmentedButton(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                    modifier = Modifier.testTag("story_tab_$index")
                ) {
                    Text(title, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeNovel == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Create or select a novel to organize its bible and timeline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        when (selectedTab) {
            0 -> {
                // Novel Bible Tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBibleCategory == null,
                        onClick = { selectedBibleCategory = null },
                        label = { Text("All (${bibleEntries.size})") }
                    )
                    BibleCategory.entries.forEach { cat ->
                        val count = bibleEntries.count { it.category == cat.name }
                        FilterChip(
                            selected = selectedBibleCategory == cat,
                            onClick = { selectedBibleCategory = if (selectedBibleCategory == cat) null else cat },
                            label = { Text("${cat.label}${if (count > 0) " ($count)" else ""}") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val filtered = remember(bibleEntries, selectedBibleCategory) {
                    if (selectedBibleCategory == null) bibleEntries
                    else bibleEntries.filter { it.category == selectedBibleCategory!!.name }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    editingBibleEntry = null
                                    showBibleDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_bible_entry_button")
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Entry")
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("No lore entries yet", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Catalog worlds, magic rules, locations, factions, glossary terms, or generate them directly from your plot beats.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { entry ->
                            BibleEntryCard(
                                entry = entry,
                                onEdit = {
                                    editingBibleEntry = entry
                                    showBibleDialog = true
                                },
                                onDelete = { onDeleteBibleEntry(entry.id) },
                                modifier = Modifier.widthIn(max = 720.dp)
                            )
                        }
                    }
                }
            }

            1 -> {
                // Timeline Tracker Tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onRunPlotAudit,
                                enabled = timelineEvents.isNotEmpty() || chapters.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("run_plot_audit_button")
                            ) {
                                Icon(Icons.Rounded.Psychology, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Deep Plot Audit")
                            }
                            Button(
                                onClick = {
                                    editingEvent = null
                                    showTimelineDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_timeline_event_button")
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Event")
                            }
                        }
                    }

                    // Act filter chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedActFilter == null,
                                onClick = { selectedActFilter = null },
                                label = { Text("All Acts") }
                            )
                            (1L..3L).forEach { act ->
                                FilterChip(
                                    selected = selectedActFilter == act,
                                    onClick = { selectedActFilter = if (selectedActFilter == act) null else act },
                                    label = { Text("Act $act") }
                                )
                            }
                        }
                    }

                    // Deep Thinking Plot Audit Card
                    item {
                        AnimatedVisibility(visible = plotAuditState !is GenerationState.Idle) {
                            PlotAuditResultCard(
                                state = plotAuditState,
                                onDismiss = onDismissPlotAudit,
                                modifier = Modifier.widthIn(max = 720.dp)
                            )
                        }
                    }

                    val eventsFiltered = timelineEvents.filter { selectedActFilter == null || it.actNumber == selectedActFilter }
                    if (eventsFiltered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Timeline is clear", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Track chronological story events across Acts 1–3, link chapters, and run a Deep Thinking audit for pacing and continuity.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(eventsFiltered, key = { _, ev -> ev.id }) { idx, ev ->
                            val linkedChapter = chapters.firstOrNull { it.id == ev.chapterId }
                            TimelineEventRow(
                                event = ev,
                                linkedChapterTitle = linkedChapter?.title,
                                isFirst = idx == 0,
                                isLast = idx == eventsFiltered.lastIndex,
                                onEdit = {
                                    editingEvent = ev
                                    showTimelineDialog = true
                                },
                                onMoveUp = { onMoveTimelineEvent(ev.id, true) },
                                onMoveDown = { onMoveTimelineEvent(ev.id, false) },
                                onDelete = { onDeleteTimelineEvent(ev.id) },
                                onOpenChapter = { linkedChapter?.let { onJumpToChapter(it.id) } },
                                modifier = Modifier.widthIn(max = 720.dp)
                            )
                        }
                    }
                }
            }

            2 -> {
                // Full Synopsis & Act Outline Tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "MAIN SYNOPSIS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(onClick = { onEditNovel(activeNovel) }) {
                                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = activeNovel.synopsis.ifBlank { "No synopsis written yet. Tap Edit to draft your overview or generate one from beats." },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "POV: ${activeNovel.povStyle}  ·  Style: ${activeNovel.writingStyle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    val grouped = chapters.groupBy { it.actNumber }.toSortedMap()
                    grouped.forEach { (act, actChapters) ->
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "ACT $act",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                actChapters.forEach { ch ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onJumpToChapter(ch.id) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = ch.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = PlayfairDisplayFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${ch.wordCount} w",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (ch.summary.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = ch.summary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
    }

    if (showBibleDialog) {
        BibleEntryEditorDialog(
            initial = editingBibleEntry,
            onDismiss = { showBibleDialog = false },
            onSave = { cat, title, summary, details, tags ->
                onSaveBibleEntry(editingBibleEntry?.id, cat, title, summary, details, tags)
                showBibleDialog = false
            }
        )
    }

    if (showTimelineDialog) {
        TimelineEventEditorDialog(
            initial = editingEvent,
            chapters = chapters,
            onDismiss = { showTimelineDialog = false },
            onSave = { title, dateLabel, act, desc, chId, chars, status ->
                onSaveTimelineEvent(editingEvent?.id, title, dateLabel, act, desc, chId, chars, status)
                showTimelineDialog = false
            }
        )
    }
}

@Composable
private fun BibleEntryCard(
    entry: BibleEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = BibleCategory.fromRaw(entry.category)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, "Edit entry", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete entry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.details.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.details,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraFontFamily),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (entry.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineEventRow(
    event: TimelineEvent,
    linkedChapterTitle: String?,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onOpenChapter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Timeline spine dot
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(86.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .weight(1f)
                .clickable { onEdit() }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${event.storyDateLabel.ifBlank { "Undated" }} · ACT ${event.actNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = TimelineStatus.fromRaw(event.status).label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlayfairDisplayFontFamily),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (event.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (linkedChapterTitle != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Linked: $linkedChapterTitle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.clickable { onOpenChapter() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onMoveUp, enabled = !isFirst) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "Move up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = !isLast) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Move down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, "Edit event", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete event", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlotAuditResultCard(
    state: GenerationState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Psychology, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("DEEP THINKING PLOT AUDIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "Close audit", modifier = Modifier.size(18.dp))
                }
            }
            when (state) {
                GenerationState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Analyzing pacing, arcs, and continuity with Deep Thinking...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is GenerationState.Streaming -> Text(state.text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraFontFamily))
                is GenerationState.Ready -> Text(state.text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraFontFamily))
                is GenerationState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                GenerationState.Idle -> {}
            }
        }
    }
}

@Composable
private fun BibleEntryEditorDialog(
    initial: BibleEntry?,
    onDismiss: () -> Unit,
    onSave: (BibleCategory, String, String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(BibleCategory.fromRaw(initial?.category)) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var summary by remember { mutableStateOf(initial?.summary.orEmpty()) }
    var details by remember { mutableStateOf(initial?.details.orEmpty()) }
    var tags by remember { mutableStateOf(initial?.tags?.joinToString(", ").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Bible Entry" else "Edit Bible Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BibleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Short Summary") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Lore & Details") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(category, title, summary, details, tags) }, enabled = title.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TimelineEventEditorDialog(
    initial: TimelineEvent?,
    chapters: List<Chapter>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String?, String, TimelineStatus) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var dateLabel by remember { mutableStateOf(initial?.storyDateLabel.orEmpty()) }
    var act by remember { mutableStateOf(initial?.actNumber ?: 1L) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var selectedChapterId by remember { mutableStateOf(initial?.chapterId) }
    var charsRaw by remember { mutableStateOf(initial?.characterNames?.joinToString(", ").orEmpty()) }
    var status by remember { mutableStateOf(TimelineStatus.fromRaw(initial?.status)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Timeline Event" else "Edit Timeline Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("In-Story Date (e.g. Day 3, Dusk)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1L..3L).forEach { a ->
                        FilterChip(selected = act == a, onClick = { act = a }, label = { Text("Act $a") })
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("What happens") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = charsRaw, onValueChange = { charsRaw = it }, label = { Text("Characters (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (chapters.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chapters.take(6).forEach { ch ->
                            FilterChip(
                                selected = selectedChapterId == ch.id,
                                onClick = { selectedChapterId = if (selectedChapterId == ch.id) null else ch.id },
                                label = { Text(ch.title.take(14)) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimelineStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, dateLabel, act, description, selectedChapterId, charsRaw, status) }, enabled = title.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
