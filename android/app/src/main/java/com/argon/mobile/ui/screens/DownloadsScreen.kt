package com.argon.mobile.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    strings: UiStrings,
    urlInput: String,
    onUrlChange: (String) -> Unit,
    onStartDownload: (String) -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var showAdvancedSheet by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val filtered = remember(items, searchQuery, filter) {
        items.filter { item ->
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> !item.status.equals("Completed", ignoreCase = true)
                DownloadFilter.COMPLETED -> item.status.equals("Completed", ignoreCase = true)
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.filename.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = { Text(strings.urlPlaceholder, color = ArgonTextSecondary) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.merge(TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr)),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArgonPrimary,
                            unfocusedBorderColor = ArgonBorder,
                            focusedContainerColor = ArgonSurfaceVariant,
                            unfocusedContainerColor = ArgonSurfaceVariant,
                            focusedTextColor = ArgonTextPrimary,
                            unfocusedTextColor = ArgonTextPrimary
                        ),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(onClick = { onUrlChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = strings.clearInput, tint = ArgonTextSecondary)
                                    }
                                }
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                    if (!clip.isNullOrBlank()) onUrlChange(clip)
                                }) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = strings.paste, tint = ArgonPrimary)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = urlInput.isNotBlank(),
                            onClick = { onStartDownload(urlInput) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArgonPrimary,
                                contentColor = ArgonOnPrimary,
                                disabledContainerColor = ArgonSurfaceVariant,
                                disabledContentColor = ArgonTextSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.startDownload, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { showAdvancedSheet = true },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = strings.advancedOptions, tint = ArgonPrimary)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activeCount = items.count { !it.status.equals("Completed", ignoreCase = true) }
                    val completedCount = items.size - activeCount
                    DownloadFilter.entries.forEach { entry ->
                        val label = when (entry) {
                            DownloadFilter.ALL -> "${strings.filterAll} (${items.size})"
                            DownloadFilter.ACTIVE -> "${strings.filterActive} ($activeCount)"
                            DownloadFilter.COMPLETED -> "${strings.filterCompleted} ($completedCount)"
                        }
                        val selected = filter == entry
                        Surface(
                            color = if (selected) ArgonPrimary else ArgonSurface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { filter = entry }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) ArgonOnPrimary else ArgonTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (items.isNotEmpty()) {
                    TextButton(onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedIds = emptySet()
                    }) {
                        Text(
                            text = if (selectionMode) strings.cancelSelect else strings.selectMode,
                            color = ArgonPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (selectionMode && selectedIds.isNotEmpty()) {
            item {
                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(onClick = {
                            EngineHolder.batchPause(selectedIds)
                            selectionMode = false
                            selectedIds = emptySet()
                        }) { Text(strings.pauseSelected, color = ArgonPrimary) }

                        TextButton(onClick = {
                            EngineHolder.batchResume(selectedIds)
                            selectionMode = false
                            selectedIds = emptySet()
                        }) { Text(strings.resumeSelected, color = ArgonPrimary) }

                        TextButton(onClick = {
                            EngineHolder.batchRemove(selectedIds)
                            selectionMode = false
                            selectedIds = emptySet()
                        }) { Text(strings.deleteSelected, color = ArgonError) }
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, color = ArgonTextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ArgonTextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArgonBorder,
                        unfocusedBorderColor = ArgonBorder,
                        focusedContainerColor = ArgonSurface,
                        unfocusedContainerColor = ArgonSurface,
                        focusedTextColor = ArgonTextPrimary,
                        unfocusedTextColor = ArgonTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = null,
                            tint = ArgonTextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (items.isEmpty()) strings.noDownloads else strings.noMatches,
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonTextPrimary
                        )
                        if (items.isEmpty()) {
                            Text(
                                text = strings.emptyDownloadsHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                    if (!clip.isNullOrBlank()) onUrlChange(clip)
                                },
                                border = BorderStroke(1.dp, ArgonBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.pasteAndStart, color = ArgonPrimary)
                            }
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val isSelected = item.id in selectedIds
                DownloadItemCard(
                    item = item,
                    strings = strings,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    onToggleSelect = {
                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                    },
                    onLongPress = {
                        selectionMode = true
                        selectedIds = selectedIds + item.id
                    }
                )
            }
        }
    }

    if (showAdvancedSheet) {
        AdvancedDownloadSheet(
            initialUrl = urlInput,
            strings = strings,
            onDismiss = { showAdvancedSheet = false },
            onStart = { url, name, segments, sha256, headers ->
                EngineHolder.addDownload(url, name, segments, sha256, headers)
                onUrlChange("")
                showAdvancedSheet = false
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    strings: UiStrings,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
) {
    val ext = item.filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val isDownloading = item.status.equals("Downloading", ignoreCase = true)
    val isCompleted = item.status.equals("Completed", ignoreCase = true)

    Surface(
        color = if (selected) ArgonSurfaceVariant else ArgonSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() },
                onLongClick = onLongPress
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (selected) ArgonPrimary else ArgonBorder
                    )
                }

                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArgonBorder)
                ) {
                    Text(
                        text = ext,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCompleted) ArgonSuccess else ArgonPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.filename,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    val speedStr = if (item.speedBytesPerSec > 0) {
                        " • ${formatBytes(item.speedBytesPerSec.toLong())}/s"
                    } else ""
                    Text(
                        text = "${item.status} • ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}$speedStr",
                        style = TextStyle(
                            fontSize = MaterialTheme.typography.bodySmall.fontSize,
                            fontFeatureSettings = "tnum"
                        ),
                        color = ArgonTextSecondary
                    )
                    item.exported?.let { exp ->
                        Text(
                            text = exp.displayPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (item.totalBytes > 0 && !isCompleted) {
                Spacer(Modifier.height(10.dp))
                val progress = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = ArgonPrimary,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                )
            }

            if (!selectionMode) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val exp = item.exported
                    if (isCompleted && exp?.uri != null) {
                        TextButton(onClick = { EngineHolder.openExported(exp) }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.openFile, color = ArgonPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = { EngineHolder.shareExported(exp) }) {
                            Icon(Icons.Default.Share, contentDescription = strings.shareFile, tint = ArgonPrimary)
                        }
                    } else if (isDownloading) {
                        IconButton(onClick = { EngineHolder.pauseDownload(item.id) }) {
                            Icon(Icons.Default.Pause, contentDescription = null, tint = ArgonPrimary)
                        }
                    } else if (!isCompleted) {
                        IconButton(onClick = { EngineHolder.resumeDownload(item.id) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ArgonPrimary)
                        }
                    }
                    IconButton(onClick = { EngineHolder.removeDownload(item.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = ArgonTextSecondary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedDownloadSheet(
    initialUrl: String,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onStart: (String, String?, Int?, String?, String?) -> Unit,
) {
    var url by remember { mutableStateOf(initialUrl) }
    var filename by remember { mutableStateOf("") }
    var segments by remember { mutableStateOf("") }
    var sha256 by remember { mutableStateOf("") }
    var headersJson by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.advancedOptions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(strings.urlPlaceholder) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { url = EngineHolder.cleanUrl(url) }) {
                        Icon(Icons.Default.CleaningServices, contentDescription = strings.cleanLink, tint = ArgonPrimary)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = filename,
                onValueChange = { filename = it },
                label = { Text(strings.customFilename) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = segments,
                onValueChange = { segments = it.filter { c -> c.isDigit() } },
                label = { Text(strings.segmentsCount) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sha256,
                onValueChange = { sha256 = it },
                label = { Text(strings.expectedSha256) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = headersJson,
                onValueChange = { headersJson = it },
                label = { Text(strings.customHeadersJson) },
                placeholder = { Text("{\"Authorization\":\"Bearer ...\"}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.cancel, color = ArgonTextSecondary) }

                Button(
                    enabled = url.isNotBlank(),
                    onClick = {
                        onStart(
                            url,
                            filename.takeIf { it.isNotBlank() },
                            segments.toIntOrNull()?.coerceIn(1, 32),
                            sha256.takeIf { it.isNotBlank() },
                            headersJson.takeIf { it.isNotBlank() }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.applyAndDownload) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return String.format("%.1f %s", value, units[idx])
}
