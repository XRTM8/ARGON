package com.argon.mobile.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.MediaFormatItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.InAppBrowserDialog
import com.argon.mobile.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED, ERROR }
private enum class MediaTab { VIDEO, AUDIO, IMAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    strings: UiStrings,
    urlInput: String,
    probingMedia: Boolean,
    mediaProbe: MediaProbeResult?,
    mediaProbeError: String?,
    onUrlChange: (String) -> Unit,
    onStartDownload: (String, String?) -> Unit,
    onOpenFlow: () -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var showAdvancedSheet by remember { mutableStateOf(false) }
    var showInAppBrowser by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }
    var inspectorItem by remember { mutableStateOf<DownloadItem?>(null) }
    var refreshUrlItem by remember { mutableStateOf<DownloadItem?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmClearCompleted by remember { mutableStateOf(false) }
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }

    fun refreshClipboardCandidate() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
        clipboardCandidate = clip?.takeIf {
            it.startsWith("http://") || it.startsWith("https://") || it.startsWith("magnet:?")
        }
    }

    LaunchedEffect(Unit) { refreshClipboardCandidate() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshClipboardCandidate()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Media picker state synced with current probe result
    var mediaTab by remember { mutableStateOf(MediaTab.VIDEO) }
    var selectedFormatId by remember { mutableStateOf<String?>(null) } // null = Best Auto
    var lastProbedUrl by remember { mutableStateOf<String?>(null) }

    // Auto-probe when a social/media URL is entered
    LaunchedEffect(urlInput) {
        val trimmed = urlInput.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return@LaunchedEffect
        if (mediaProbe?.url == trimmed) return@LaunchedEffect
        val platform = EngineHolder.detectPlatform(trimmed)
        if (platform != "direct" && platform != "other") {
            delay(350)
            EngineHolder.probeMedia(trimmed)
        }
    }

    // Reset tab/format selection ONLY when a genuinely new URL probe arrives, and open Seal-style sheet
    LaunchedEffect(mediaProbe?.url) {
        val probe = mediaProbe ?: return@LaunchedEffect
        if (probe.url == lastProbedUrl) return@LaunchedEffect
        lastProbedUrl = probe.url
        val hasVideo = probe.formats.any { it.hasVideo }
        val hasAudio = probe.formats.any { !it.hasVideo && it.hasAudio }
        mediaTab = when {
            hasVideo -> MediaTab.VIDEO
            hasAudio -> MediaTab.AUDIO
            else -> MediaTab.IMAGE
        }
        selectedFormatId = null // default to Best Auto
        showMediaSheet = true
    }

    val batchUrls = remember(urlInput) {
        extractBatchUrls(urlInput)
    }

    val categories = remember(items) {
        items.map { it.category.lowercase() }.distinct().filter { it.isNotBlank() }
    }

    val filtered = remember(items, searchQuery, filter, categoryFilter) {
        items.filter { item ->
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> !item.status.equals("completed", ignoreCase = true) &&
                    !item.status.equals("error", ignoreCase = true)
                DownloadFilter.COMPLETED -> item.status.equals("completed", ignoreCase = true)
                DownloadFilter.ERROR -> item.status.equals("error", ignoreCase = true)
            }
            val matchesCategory = categoryFilter == null || item.category.equals(categoryFilter, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() ||
                item.filename.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true) ||
                (item.mediaTitle?.contains(searchQuery, ignoreCase = true) == true)
            matchesFilter && matchesCategory && matchesQuery
        }
    }

    fun triggerSubmit() {
        if (urlInput.isBlank()) return
        focusManager.clearFocus()
        if (batchUrls.size > 1) {
            batchUrls.forEach { u -> EngineHolder.addDownload(u) }
            onUrlChange("")
        } else {
            val probe = mediaProbe
            val muxPair = if (probe != null && mediaTab == MediaTab.VIDEO) {
                findHdMuxPair(probe, selectedFormatId)
            } else null
            if (probe != null && muxPair != null) {
                EngineHolder.addHdMuxedDownload(urlInput, probe, muxPair.first, muxPair.second)
                onUrlChange("")
            } else {
                val mediaJson = buildMediaInfoJson(probe, mediaTab, selectedFormatId)
                onStartDownload(urlInput, mediaJson)
            }
        }
        showMediaSheet = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = {
                            Text(
                                text = strings.urlPlaceholder,
                                color = ArgonTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { triggerSubmit() }),
                        textStyle = LocalTextStyle.current.merge(TextStyle(textDirection = TextDirection.Ltr)),
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedContainerColor = ArgonSurfaceVariant,
                            unfocusedContainerColor = ArgonSurfaceVariant,
                            focusedTextColor = ArgonTextPrimary,
                            unfocusedTextColor = ArgonTextPrimary,
                            cursorColor = ArgonAccent
                        ),
                        trailingIcon = if (urlInput.isNotEmpty()) {
                            {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = strings.clearInput, tint = ArgonTextSecondary)
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OmniActionPill(
                            icon = Icons.Default.ContentPaste,
                            label = strings.paste,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                if (!clip.isNullOrBlank()) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUrlChange(clip)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OmniActionPill(
                            icon = Icons.Default.Public,
                            label = strings.inAppBrowserTitle,
                            onClick = { showInAppBrowser = true },
                            modifier = Modifier.weight(1.2f)
                        )
                        OmniActionPill(
                            icon = Icons.Default.Tune,
                            label = strings.advancedOptions,
                            onClick = { showAdvancedSheet = true },
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    val clipPreview = clipboardCandidate
                    AnimatedVisibility(visible = urlInput.isBlank() && clipPreview != null) {
                        if (clipPreview != null) {
                            Surface(
                                color = ArgonSurfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUrlChange(clipPreview)
                                        clipboardCandidate = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = null,
                                        tint = ArgonAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.clipboardReady,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ArgonAccent
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = clipPreview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ArgonTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = strings.paste,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ArgonTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (probingMedia) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ArgonAccent
                            )
                            Text(
                                text = strings.probingMedia,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary
                            )
                        }
                    } else if (!mediaProbeError.isNullOrBlank()) {
                        Text(
                            text = mediaProbeError,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonWarning,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AnimatedVisibility(visible = urlInput.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { triggerSubmit() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArgonAccent,
                                    contentColor = ArgonOnAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                val btnLabel = if (batchUrls.size > 1) "${strings.startDownload} (${batchUrls.size})" else strings.startDownload
                                Text(btnLabel, fontWeight = FontWeight.SemiBold)
                            }

                            if (!probingMedia) {
                                Surface(
                                    color = ArgonSurfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (mediaProbe?.url == urlInput.trim()) {
                                                showMediaSheet = true
                                            } else {
                                                EngineHolder.probeMedia(urlInput)
                                            }
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = if (mediaProbe?.url == urlInput.trim()) strings.chooseFormatTitle else strings.probeMediaBtn,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ArgonTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                val completedCount = items.count { it.status.equals("completed", ignoreCase = true) }
                val errorCount = items.count { it.status.equals("error", ignoreCase = true) }
                val activeCount = items.size - completedCount - errorCount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        DownloadFilter.entries.forEach { entry ->
                            if (entry == DownloadFilter.ERROR && errorCount == 0) return@forEach
                            val label = when (entry) {
                                DownloadFilter.ALL -> "${strings.filterAll} (${items.size})"
                                DownloadFilter.ACTIVE -> if (activeCount > 0) "${strings.filterActive} ($activeCount)" else strings.filterActive
                                DownloadFilter.COMPLETED -> if (completedCount > 0) "${strings.filterCompleted} ($completedCount)" else strings.filterCompleted
                                DownloadFilter.ERROR -> "${strings.statusError} ($errorCount)"
                            }
                            val selected = filter == entry
                            Surface(
                                color = if (selected) ArgonSurfaceElevated else ArgonSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        filter = entry
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (completedCount > 0 && !selectionMode) {
                            IconButton(
                                onClick = { confirmClearCompleted = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.CleaningServices,
                                    contentDescription = strings.clearCompleted,
                                    tint = ArgonTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        TextButton(onClick = {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedIds = emptySet()
                        }) {
                            Text(
                                text = if (selectionMode) strings.cancelSelect else strings.selectMode,
                                color = ArgonTextPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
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

                        TextButton(onClick = { confirmBatchDelete = true }) {
                            Text(strings.deleteSelected, color = ArgonError)
                        }
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            if (categories.size > 1) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val allSelected = categoryFilter == null
                        FilterChip(
                            selected = allSelected,
                            onClick = { categoryFilter = null },
                            label = { Text(strings.filterAll, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArgonPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = ArgonPrimary
                            )
                        )
                        categories.forEach { cat ->
                            val selected = categoryFilter == cat
                            FilterChip(
                                selected = selected,
                                onClick = { categoryFilter = if (selected) null else cat },
                                label = { Text(cat.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArgonPrimary.copy(alpha = 0.2f),
                                    selectedLabelColor = ArgonPrimary
                                )
                            )
                        }
                    }
                }
            }

            if (items.size >= 4) {
                item {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchPlaceholder, color = ArgonTextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ArgonTextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = ArgonSurface,
                            unfocusedContainerColor = ArgonSurface,
                            focusedTextColor = ArgonTextPrimary,
                            unfocusedTextColor = ArgonTextPrimary,
                            cursorColor = ArgonAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                if (items.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EmptyQuickActionCard(
                                icon = Icons.Default.ContentPaste,
                                title = strings.paste,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                    if (!clip.isNullOrBlank()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUrlChange(clip)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            EmptyQuickActionCard(
                                icon = Icons.Default.Public,
                                title = strings.inAppBrowserTitle,
                                onClick = { showInAppBrowser = true },
                                modifier = Modifier.weight(1f)
                            )
                            EmptyQuickActionCard(
                                icon = Icons.Default.Share,
                                title = strings.receiveViaFlow,
                                onClick = onOpenFlow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = strings.emptyDownloadsHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = ArgonTextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = strings.noMatches,
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonTextPrimary
                        )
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
                    },
                    onOpenDetails = { inspectorItem = item },
                    onRequestRefreshUrl = { refreshUrlItem = item }
                )
            }
        }
    }

    if (showAdvancedSheet) {
        AdvancedDownloadSheet(
            initialUrl = urlInput,
            strings = strings,
            onDismiss = { showAdvancedSheet = false },
            onStart = { url, name, segments, sha256, headers, mirrors ->
                EngineHolder.addDownload(
                    url = url,
                    filename = name,
                    segmentCount = segments,
                    expectedSha256 = sha256,
                    headersJson = headers,
                    mirrors = mirrors
                )
                onUrlChange("")
                showAdvancedSheet = false
            }
        )
    }

    inspectorItem?.let { current ->
        val latest = items.find { it.id == current.id } ?: current
        TaskInspectorSheet(
            item = latest,
            strings = strings,
            onDismiss = { inspectorItem = null },
            onRequestRefreshUrl = {
                inspectorItem = null
                refreshUrlItem = latest
            }
        )
    }

    refreshUrlItem?.let { target ->
        RefreshUrlDialog(
            item = target,
            strings = strings,
            onDismiss = { refreshUrlItem = null },
            onConfirm = { newUrl ->
                EngineHolder.refreshDownloadUrl(target.id, newUrl)
                refreshUrlItem = null
            }
        )
    }

    if (showInAppBrowser) {
        InAppBrowserDialog(
            initialUrl = urlInput,
            strings = strings,
            onDismiss = { showInAppBrowser = false },
            onCaptureDownload = { capturedUrl, capturedName, capturedHeaders ->
                EngineHolder.addDownload(
                    url = capturedUrl,
                    filename = capturedName,
                    headersJson = capturedHeaders
                )
                onUrlChange("")
                showInAppBrowser = false
            }
        )
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            containerColor = ArgonSurface,
            title = { Text("${strings.deleteSelected} (${selectedIds.size})", color = ArgonTextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        EngineHolder.batchRemove(selectedIds)
                        selectionMode = false
                        selectedIds = emptySet()
                        confirmBatchDelete = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArgonError, contentColor = ArgonTextPrimary)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }) {
                    Text(strings.cancel, color = ArgonTextSecondary)
                }
            }
        )
    }

    if (confirmClearCompleted) {
        AlertDialog(
            onDismissRequest = { confirmClearCompleted = false },
            containerColor = ArgonSurface,
            title = { Text(strings.clearCompleted, color = ArgonTextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        EngineHolder.clearCompletedDownloads()
                        confirmClearCompleted = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCompleted = false }) {
                    Text(strings.cancel, color = ArgonTextSecondary)
                }
            }
        )
    }

    val activeProbe = mediaProbe
    if (showMediaSheet && activeProbe != null) {
        MediaPickerSheet(
            probe = activeProbe,
            strings = strings,
            selectedTab = mediaTab,
            selectedFormatId = selectedFormatId,
            onSelectTab = { tab ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                mediaTab = tab
                selectedFormatId = null
            },
            onSelectFormat = { fmtId ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedFormatId = fmtId
            },
            onDismiss = { showMediaSheet = false },
            onStartDownload = { triggerSubmit() }
        )
    }
}

@Composable
private fun OmniActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ArgonSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ArgonTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ArgonTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyQuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ArgonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ArgonSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ArgonAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = ArgonTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaPickerSheet(
    probe: MediaProbeResult,
    strings: UiStrings,
    selectedTab: MediaTab,
    selectedFormatId: String?,
    onSelectTab: (MediaTab) -> Unit,
    onSelectFormat: (String?) -> Unit,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
) {
    val videos = remember(probe) { probe.formats.filter { it.hasVideo } }
    val audios = remember(probe) { probe.formats.filter { !it.hasVideo && it.hasAudio } }
    val images = remember(probe) { probe.formats.filter { !it.hasVideo && !it.hasAudio } }

    val thumbBitmap by produceState<ImageBitmap?>(initialValue = probe.thumbnail?.let { thumbnailCache.get(it) }, key1 = probe.thumbnail) {
        val url = probe.thumbnail ?: return@produceState
        thumbnailCache.get(url)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/133.0.0.0 Mobile Safari/537.36")
                }
                val bytes = conn.inputStream.use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 480) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also { bmp ->
                    thumbnailCache.put(url, bmp)
                }
            }.getOrNull()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 88.dp, height = 54.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = probe.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOfNotNull(
                        probe.platform.uppercase(),
                        probe.uploader,
                        probe.duration?.takeIf { it > 0 }?.let { formatEta(it.toLong()) }
                    ).joinToString(" • ")
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (videos.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabVideo} (${videos.size})",
                        icon = Icons.Default.Videocam,
                        selected = selectedTab == MediaTab.VIDEO,
                        onClick = { onSelectTab(MediaTab.VIDEO) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (audios.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabAudio} (${audios.size})",
                        icon = Icons.Default.Audiotrack,
                        selected = selectedTab == MediaTab.AUDIO,
                        onClick = { onSelectTab(MediaTab.AUDIO) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (images.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabImage} (${images.size})",
                        icon = Icons.Default.Image,
                        selected = selectedTab == MediaTab.IMAGE,
                        onClick = { onSelectTab(MediaTab.IMAGE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val activeFormats = when (selectedTab) {
                MediaTab.VIDEO -> videos
                MediaTab.AUDIO -> audios
                MediaTab.IMAGE -> images
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selectedTab != MediaTab.IMAGE) {
                    item {
                        FormatListRow(
                            title = strings.bestQualityAuto,
                            subtitle = if (selectedTab == MediaTab.VIDEO) strings.muxedTag else "M4A / MP3",
                            selected = selectedFormatId == null,
                            onClick = { onSelectFormat(null) }
                        )
                    }
                }
                items(activeFormats, key = { it.id }) { fmt ->
                    val sizePart = fmt.filesize?.takeIf { it > 0 }?.let { " • ${formatBytes(it)}" } ?: ""
                    val tag = when {
                        fmt.hasVideo && fmt.hasAudio -> strings.muxedTag
                        fmt.hasVideo -> strings.videoOnlyTag
                        else -> fmt.ext.uppercase()
                    }
                    FormatListRow(
                        title = "${fmt.resolution} • ${fmt.ext.uppercase()}$sizePart",
                        subtitle = tag,
                        selected = selectedFormatId == fmt.id,
                        onClick = { onSelectFormat(fmt.id) }
                    )
                }
            }

            Button(
                onClick = onStartDownload,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArgonAccent,
                    contentColor = ArgonOnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.startDownload, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FormatListRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ArgonTextPrimary
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) ArgonAccent else ArgonTextSecondary
                )
            }
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = ArgonAccent,
                    unselectedColor = ArgonTextMuted
                )
            )
        }
    }
}

private val thumbnailCache = LruCache<String, ImageBitmap>(24)

@Composable
private fun MediaPickerPanel(
    probe: MediaProbeResult,
    strings: UiStrings,
    selectedTab: MediaTab,
    selectedFormatId: String?,
    onSelectTab: (MediaTab) -> Unit,
    onSelectFormat: (String?) -> Unit,
) {
    val videos = remember(probe) { probe.formats.filter { it.hasVideo } }
    val audios = remember(probe) { probe.formats.filter { !it.hasVideo && it.hasAudio } }
    val images = remember(probe) { probe.formats.filter { !it.hasVideo && !it.hasAudio } }

    val thumbBitmap by produceState<ImageBitmap?>(initialValue = probe.thumbnail?.let { thumbnailCache.get(it) }, key1 = probe.thumbnail) {
        val url = probe.thumbnail ?: return@produceState
        thumbnailCache.get(url)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/133.0.0.0 Mobile Safari/537.36")
                }
                val bytes = conn.inputStream.use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 480) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also { bmp ->
                    thumbnailCache.put(url, bmp)
                }
            }.getOrNull()
        }
    }

    Surface(
        color = ArgonSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 72.dp, height = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = probe.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ArgonTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ArgonBorder)
                ) {
                    Text(
                        text = probe.platform.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            val metaLine = listOfNotNull(
                probe.uploader,
                probe.duration?.takeIf { it > 0 }?.let { formatEta(it.toLong()) }
            ).joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextSecondary
                )
            }

            // Media Type Tabs: Video / Audio / Image
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (videos.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabVideo} (${videos.size})",
                        icon = Icons.Default.Videocam,
                        selected = selectedTab == MediaTab.VIDEO,
                        onClick = { onSelectTab(MediaTab.VIDEO) }
                    )
                }
                if (audios.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabAudio} (${audios.size})",
                        icon = Icons.Default.Audiotrack,
                        selected = selectedTab == MediaTab.AUDIO,
                        onClick = { onSelectTab(MediaTab.AUDIO) }
                    )
                }
                if (images.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabImage} (${images.size})",
                        icon = Icons.Default.Image,
                        selected = selectedTab == MediaTab.IMAGE,
                        onClick = { onSelectTab(MediaTab.IMAGE) }
                    )
                }
            }

            val activeFormats = when (selectedTab) {
                MediaTab.VIDEO -> videos
                MediaTab.AUDIO -> audios
                MediaTab.IMAGE -> images
            }

            if (activeFormats.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (selectedTab != MediaTab.IMAGE) {
                        FormatChip(
                            title = strings.bestQualityAuto,
                            subtitle = if (selectedTab == MediaTab.VIDEO) strings.muxedTag else "M4A / MP3",
                            selected = selectedFormatId == null,
                            onClick = { onSelectFormat(null) }
                        )
                    }
                    activeFormats.forEach { fmt ->
                        val sizePart = fmt.filesize?.takeIf { it > 0 }?.let { " • ${formatBytes(it)}" } ?: ""
                        val tag = when {
                            fmt.hasVideo && fmt.hasAudio -> strings.muxedTag
                            fmt.hasVideo -> strings.videoOnlyTag
                            else -> fmt.ext.uppercase()
                        }
                        FormatChip(
                            title = "${fmt.resolution} (${fmt.ext.uppercase()})$sizePart",
                            subtitle = tag,
                            selected = selectedFormatId == fmt.id,
                            onClick = { onSelectFormat(fmt.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ArgonAccent else ArgonTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) ArgonTextPrimary else ArgonTextSecondary
            )
        }
    }
}

@Composable
private fun FormatChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurface,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.6f)) else BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ArgonTextPrimary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ArgonAccent else ArgonTextSecondary
            )
        }
    }
}

private fun buildMediaInfoJson(
    probe: MediaProbeResult?,
    tab: MediaTab,
    selectedFormatId: String?,
): String? {
    if (probe == null) return null
    val isAudio = tab == MediaTab.AUDIO
    val chosen: MediaFormatItem? = when {
        selectedFormatId != null -> probe.formats.find { it.id == selectedFormatId }
        isAudio -> probe.formats.filter { !it.hasVideo && it.hasAudio }
            .maxByOrNull { it.filesize ?: 0L }
        tab == MediaTab.IMAGE -> probe.formats.firstOrNull { !it.hasVideo && !it.hasAudio }
        else -> {
            probe.formats.filter { it.hasVideo && it.hasAudio }
                .maxByOrNull { it.filesize ?: 0L }
                ?: probe.formats.filter { it.hasVideo }.maxByOrNull { it.filesize ?: 0L }
        }
    }
    return JSONObject().apply {
        put("title", probe.title)
        probe.uploader?.let { put("author", it) }
        probe.thumbnail?.let { put("thumbnail", it) }
        put("platform", probe.platform)
        probe.duration?.let { put("duration", it) }
        put("isAudioOnly", isAudio)
        chosen?.let {
            put("selectedFormatId", it.id)
            put("quality", it.resolution)
        }
    }.toString()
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
    onOpenDetails: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
) {
    val ext = item.filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val isDownloading = item.status.equals("downloading", ignoreCase = true)
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    val isError = item.status.equals("error", ignoreCase = true)
    val statusLabel = localizedStatus(item.status, strings)
    val statusColor = when {
        isCompleted -> ArgonSuccess
        isError -> ArgonError
        isDownloading -> ArgonAccent
        else -> ArgonTextSecondary
    }

    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurface,
        shape = RoundedCornerShape(18.dp),
        border = when {
            selected -> BorderStroke(1.dp, ArgonAccent)
            isError -> BorderStroke(1.dp, ArgonError.copy(alpha = 0.45f))
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onOpenDetails() },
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
                        color = statusColor,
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
                    val speedStr = if (isDownloading && item.speedBytesPerSec > 0) {
                        "${formatBytes(item.speedBytesPerSec.toLong())}/s"
                    } else ""
                    val etaStr = if (isDownloading && item.etaSeconds > 0) {
                        formatEta(item.etaSeconds)
                    } else ""
                    val sizeStr = if (item.totalBytes > 0) {
                        "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
                    } else if (item.downloadedBytes > 0) {
                        formatBytes(item.downloadedBytes)
                    } else ""
                    val ltrMetrics = listOf(sizeStr, speedStr, etaStr)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = statusColor
                        )
                        if (ltrMetrics.isNotBlank()) {
                            Text("•", style = MaterialTheme.typography.bodySmall, color = ArgonTextMuted)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = ltrMetrics,
                                    style = TextStyle(
                                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ArgonTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (!item.errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonError,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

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
                    color = if (isError) ArgonError else ArgonAccent,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            } else if (isDownloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    color = ArgonAccent,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            if (!selectionMode) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val exp = item.exported
                    if (isCompleted && exp?.uri != null) {
                        TextButton(onClick = { EngineHolder.openExported(exp) }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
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
                    } else if (isError) {
                        TextButton(onClick = { EngineHolder.restartDownload(item.id) }) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.retry, color = ArgonPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = onRequestRefreshUrl) {
                            Icon(Icons.Default.PlayArrow, contentDescription = strings.refreshUrl, tint = ArgonTextSecondary)
                        }
                    } else if (!isCompleted) {
                        IconButton(onClick = { EngineHolder.resumeDownload(item.id) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ArgonPrimary)
                        }
                    }
                    IconButton(onClick = onOpenDetails) {
                        Icon(Icons.Default.Info, contentDescription = strings.taskDetails, tint = ArgonTextSecondary)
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
private fun TaskInspectorSheet(
    item: DownloadItem,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
) {
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.taskDetails, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(item.filename, style = MaterialTheme.typography.titleSmall, color = ArgonPrimary)

            DetailRow(strings.statusReady, localizedStatus(item.status, strings))
            if (item.totalBytes > 0) {
                DetailRow("Size", "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}")
            }
            if (item.chunksCount > 1) {
                DetailRow(strings.segmentsProgress, "${item.completedChunks} / ${item.chunksCount}")
            }
            if (item.etaSeconds > 0) {
                DetailRow(strings.etaLabel, formatEta(item.etaSeconds))
            }
            if (!item.mediaQuality.isNullOrBlank()) {
                DetailRow("Quality", item.mediaQuality)
            }
            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ArgonError
                )
            }
            Text(
                text = item.originalUrl.ifBlank { item.url },
                style = MaterialTheme.typography.labelSmall,
                color = ArgonTextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (item.checksumVerified == true) {
                Text(strings.hashVerified, style = MaterialTheme.typography.labelMedium, color = ArgonSuccess)
            } else if (item.checksumVerified == false) {
                Text(strings.hashMismatch, style = MaterialTheme.typography.labelMedium, color = ArgonError)
            }
            if (!item.checksumActual.isNullOrBlank()) {
                Text(
                    text = "SHA-256: ${item.checksumActual}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isCompleted) {
                    OutlinedButton(
                        onClick = { EngineHolder.verifyDownloadHash(item.id) },
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.verifyHash, color = ArgonPrimary)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            EngineHolder.restartDownload(item.id)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.retry, color = ArgonPrimary)
                    }
                    OutlinedButton(
                        onClick = onRequestRefreshUrl,
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.refreshUrl, color = ArgonPrimary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RefreshUrlDialog(
    item: DownloadItem,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var newUrl by remember { mutableStateOf(item.originalUrl.ifBlank { item.url }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        titleContentColor = ArgonTextPrimary,
        textContentColor = ArgonTextPrimary,
        title = { Text(strings.refreshUrl) },
        text = {
            OutlinedTextField(
                value = newUrl,
                onValueChange = { newUrl = it },
                label = { Text(strings.newUrlLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = newUrl.isNotBlank(),
                onClick = { onConfirm(newUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary)
            ) { Text(strings.applyAndDownload) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = ArgonTextSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedDownloadSheet(
    initialUrl: String,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onStart: (String, String?, Int?, String?, String?, List<String>?) -> Unit,
) {
    var url by remember { mutableStateOf(initialUrl) }
    var filename by remember { mutableStateOf("") }
    var selectedSegments by remember { mutableStateOf<Int?>(null) }
    var sha256 by remember { mutableStateOf("") }
    var headersJson by remember { mutableStateOf("") }
    var mirrorsText by remember { mutableStateOf("") }
    var showExpert by remember { mutableStateOf(false) }

    val fieldColors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = ArgonSurfaceVariant,
        unfocusedContainerColor = ArgonSurfaceVariant,
        focusedTextColor = ArgonTextPrimary,
        unfocusedTextColor = ArgonTextPrimary,
        cursorColor = ArgonAccent
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.advancedOptions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                TextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text(strings.urlPlaceholder, color = ArgonTextSecondary) },
                    maxLines = 2,
                    trailingIcon = {
                        IconButton(onClick = { url = EngineHolder.cleanUrl(url) }) {
                            Icon(Icons.Default.CleaningServices, contentDescription = strings.cleanLink, tint = ArgonAccent)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            TextField(
                value = filename,
                onValueChange = { filename = it },
                placeholder = { Text(strings.customFilename, color = ArgonTextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Text(strings.segmentsCount, style = MaterialTheme.typography.labelMedium, color = ArgonTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 8, 16, 32).forEach { seg ->
                    val selected = selectedSegments == seg
                    Surface(
                        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) null else BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedSegments = if (selected) null else seg }
                    ) {
                        Text(
                            text = seg.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            Surface(
                color = ArgonSurfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showExpert = !showExpert }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.expertOptionsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ArgonTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showExpert) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = ArgonTextSecondary
                    )
                }
            }

            if (showExpert) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(
                            value = sha256,
                            onValueChange = { sha256 = it },
                            placeholder = { Text(strings.expectedSha256, color = ArgonTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextField(
                            value = headersJson,
                            onValueChange = { headersJson = it },
                            placeholder = { Text("{\"Authorization\":\"Bearer ...\"}", color = ArgonTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextField(
                            value = mirrorsText,
                            onValueChange = { mirrorsText = it },
                            placeholder = { Text(strings.mirrorsLabel, color = ArgonTextSecondary) },
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, ArgonBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.cancel, color = ArgonTextSecondary) }

                Button(
                    enabled = url.isNotBlank(),
                    onClick = {
                        val mirrors = mirrorsText
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .takeIf { it.isNotEmpty() }
                        onStart(
                            url,
                            filename.takeIf { it.isNotBlank() },
                            selectedSegments,
                            sha256.takeIf { it.isNotBlank() },
                            headersJson.takeIf { it.isNotBlank() },
                            mirrors
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArgonAccent,
                        contentColor = ArgonOnAccent,
                        disabledContainerColor = ArgonSurfaceVariant,
                        disabledContentColor = ArgonTextMuted
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.applyAndDownload, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
