package com.argon.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.argon.core.format.formatBytes
import com.argon.core.format.middleEllipsizeFilename
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.DownloadStatus
import com.argon.core.model.HistoryEntry
import com.argon.core.model.MediaCategory
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import com.argon.ui.theme.LocalArgonIsCompact

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    categoryFilter: MediaCategory,
    searchQuery: String,
    strings: ArgonStrings,
    isArabic: Boolean,
    isExpanded: Boolean,
    onCategoryFilterChange: (MediaCategory) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenEntry: (HistoryEntry) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCompact = LocalArgonIsCompact.current
    val filtered by remember(entries, categoryFilter, searchQuery) {
        derivedStateOf {
            val needle = searchQuery.trim().lowercase()
            entries.filter { entry ->
                val matchesCat = categoryFilter == MediaCategory.ALL || entry.category == categoryFilter
                val matchesQuery = needle.isEmpty() ||
                    entry.filename.lowercase().contains(needle) ||
                    entry.url.lowercase().contains(needle)
                matchesCat && matchesQuery
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Filter + Search bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ArgonPanel,
                border = BorderStroke(1.dp, ArgonBorder),
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val categories = listOf(
                        MediaCategory.ALL to strings.filterAll,
                        MediaCategory.VIDEO to if (isArabic) "فيديو" else "Video",
                        MediaCategory.AUDIO to if (isArabic) "صوت" else "Audio",
                        MediaCategory.ARCHIVE to if (isArabic) "أرشيف" else "Archive",
                        MediaCategory.DOCUMENT to if (isArabic) "مستند" else "Doc",
                    )
                    categories.forEach { (cat, label) ->
                        val active = categoryFilter == cat
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (active) ArgonPrimary else ArgonPanel,
                            modifier = Modifier
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { onCategoryFilterChange(cat) },
                        ) {
                            Text(
                                text = label,
                                color = if (active) ArgonOnPrimary else ArgonMuted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (!isCompact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = ArgonInput,
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.width(220.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = ArgonSubtle, modifier = Modifier.size(15.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(strings.searchPlaceholder, color = ArgonSubtle, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.labelMedium.copy(color = ArgonText),
                                    cursorBrush = SolidColor(ArgonPrimary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (entries.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAll,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ArgonBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Text(if (isArabic) "مسح السجل" else "Clear All", color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ArgonPanel,
                border = BorderStroke(1.dp, ArgonBorder),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = ArgonSubtle, modifier = Modifier.size(28.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) strings.noMatches else strings.historyEmpty,
                        color = ArgonMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = if (isCompact) 96.dp else 16.dp),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    if (isExpanded) {
                        HistoryDesktopRow(
                            entry = entry,
                            strings = strings,
                            isArabic = isArabic,
                            onOpen = { onOpenEntry(entry) },
                            onRemove = { onRemoveEntry(entry.id) },
                        )
                    } else {
                        HistoryCompactCard(
                            entry = entry,
                            strings = strings,
                            isArabic = isArabic,
                            onOpen = { onOpenEntry(entry) },
                            onRemove = { onRemoveEntry(entry.id) },
                        )
                    }
                }
            }
        }
    }
}

/** 3-zone desktop history row at 64.dp height with LTR-isolated size and date. */
@Composable
private fun HistoryDesktopRow(
    entry: HistoryEntry,
    strings: ArgonStrings,
    isArabic: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val statusLabel = when (entry.status) {
        DownloadStatus.COMPLETED -> strings.statusCompleted
        DownloadStatus.ERROR -> strings.statusError
        DownloadStatus.CANCELLED -> strings.statusCancelled
        else -> entry.status.name
    }

    Surface(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(11.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Zone 1: Icon
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ArgonSurface,
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, tint = ArgonMuted, modifier = Modifier.size(16.dp))
                }
            }

            // Zone 2: Filename + URL
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ArgonLtrText(
                    text = middleEllipsizeFilename(entry.filename, maxLength = 46),
                    color = ArgonText,
                    style = MaterialTheme.typography.titleSmall,
                )
                ArgonLtrText(
                    text = entry.url,
                    color = ArgonSubtle,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            // Zone 3: Size, status, actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ArgonLtrText(
                    text = formatBytes(entry.totalBytes),
                    color = ArgonMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = statusLabel,
                    color = if (entry.status == DownloadStatus.ERROR) ArgonDanger else ArgonMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onOpen, modifier = Modifier.size(32.dp).pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = strings.openFile, tint = ArgonText, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp).pointerHoverIcon(PointerIcon.Hand)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = ArgonSubtle, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCompactCard(
    entry: HistoryEntry,
    strings: ArgonStrings,
    isArabic: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ArgonSurface,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, tint = ArgonMuted, modifier = Modifier.size(16.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ArgonLtrText(
                    text = middleEllipsizeFilename(entry.filename, maxLength = 30),
                    color = ArgonText,
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArgonLtrText(text = formatBytes(entry.totalBytes), color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                    Text("·", color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = if (entry.status == DownloadStatus.COMPLETED) strings.statusCompleted else strings.statusError,
                        color = if (entry.status == DownloadStatus.ERROR) ArgonDanger else ArgonMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = strings.openFile, tint = ArgonText, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = ArgonSubtle, modifier = Modifier.size(16.dp))
            }
        }
    }
}
