package com.argon.mobile.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.FlowPeerItem
import com.argon.mobile.FlowTransferItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.InAppBrowserDialog
import com.argon.mobile.ui.components.MediaProbeSkeletonRow
import com.argon.mobile.ui.components.SlidingCapsuleTabs
import com.argon.mobile.ui.components.performCrispTick
import com.argon.mobile.ui.theme.*
import kotlinx.coroutines.delay

private enum class DownloadFilter { ALL, ACTIVE, COMPLETED, ERROR, FLOW }
private enum class DownloadSort { DEFAULT, NAME, SIZE, PROGRESS }
internal enum class MediaTab { VIDEO, AUDIO, IMAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    strings: UiStrings,
    urlInput: String,
    probingMedia: Boolean,
    mediaProbe: MediaProbeResult?,
    mediaProbeError: String?,
    flowTransfers: List<FlowTransferItem> = emptyList(),
    flowPeers: List<FlowPeerItem> = emptyList(),
    listState: LazyListState = rememberLazyListState(),
    focusUrlSignal: Long = 0L,
    onUrlChange: (String) -> Unit,
    onStartDownload: (String, String?) -> Unit,
    onOpenFlow: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val urlFocusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var sortOrder by remember { mutableStateOf(DownloadSort.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var showAdvancedSheet by remember { mutableStateOf(false) }
    var showInAppBrowser by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }
    var inspectorItem by remember { mutableStateOf<DownloadItem?>(null) }
    var quickActionItem by remember { mutableStateOf<DownloadItem?>(null) }
    var refreshUrlItem by remember { mutableStateOf<DownloadItem?>(null) }

    LaunchedEffect(focusUrlSignal) {
        if (focusUrlSignal > 0L) {
            runCatching { urlFocusRequester.requestFocus() }
        }
    }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var selectedFlowIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmClearCompleted by remember { mutableStateOf(false) }
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }

    fun refreshClipboardCandidate() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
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
        val seen = LinkedHashSet<String>()
        for (item in items) {
            val cat = item.category.lowercase()
            if (cat.isNotBlank()) seen.add(cat)
        }
        seen.toList()
    }

    val statusCounts = remember(items) {
        var completed = 0
        var error = 0
        for (item in items) {
            if (item.status.equals("completed", ignoreCase = true)) completed++
            else if (item.status.equals("error", ignoreCase = true)) error++
        }
        Triple(items.size - completed - error, completed, error)
    }

    LaunchedEffect(statusCounts.third, flowTransfers.size, filter) {
        if ((filter == DownloadFilter.ERROR && statusCounts.third == 0) ||
            (filter == DownloadFilter.FLOW && flowTransfers.isEmpty())
        ) {
            filter = DownloadFilter.ALL
        }
    }

    val filtered = remember(items, searchQuery, filter, categoryFilter, sortOrder) {
        if (filter == DownloadFilter.FLOW) return@remember emptyList()
        val base = items.filter { item ->
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> !item.status.equals("completed", ignoreCase = true) &&
                    !item.status.equals("error", ignoreCase = true)
                DownloadFilter.COMPLETED -> item.status.equals("completed", ignoreCase = true)
                DownloadFilter.ERROR -> item.status.equals("error", ignoreCase = true)
                DownloadFilter.FLOW -> false
            }
            val matchesCategory = categoryFilter == null || item.category.equals(categoryFilter, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() ||
                item.filename.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true) ||
                (item.mediaTitle?.contains(searchQuery, ignoreCase = true) == true)
            matchesFilter && matchesCategory && matchesQuery
        }
        when (sortOrder) {
            DownloadSort.DEFAULT -> base
            DownloadSort.NAME -> base.sortedBy { it.filename.lowercase() }
            DownloadSort.SIZE -> base.sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
            DownloadSort.PROGRESS -> base.sortedByDescending {
                if (it.status.equals("completed", true)) 1.0f
                else if (it.totalBytes > 0) (it.downloadedBytes.toFloat() / it.totalBytes.toFloat()).coerceIn(0f, 1f)
                else 0f
            }
        }
    }

    val filteredFlowTransfers = remember(flowTransfers, searchQuery, filter) {
        if (filter != DownloadFilter.ALL && filter != DownloadFilter.FLOW) return@remember emptyList()
        flowTransfers.filter { tr ->
            searchQuery.isBlank() ||
                tr.name.contains(searchQuery, ignoreCase = true) ||
                tr.peerName.contains(searchQuery, ignoreCase = true)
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
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                        singleLine = false,
                        maxLines = 4,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(urlFocusRequester)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(urlFocusRequester),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OmniActionPill(
                            icon = Icons.Default.ContentPaste,
                            label = strings.paste,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
                                if (!clip.isNullOrBlank()) {
                                    view.performCrispTick()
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
                                        view.performCrispTick()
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
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            MediaProbeSkeletonRow()
                            Text(
                                text = strings.probingMedia,
                                style = MaterialTheme.typography.labelSmall,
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

        if (items.isNotEmpty() || flowTransfers.isNotEmpty()) {
            item(key = "filter_bar", contentType = "filter_bar") {
                val (activeCount, completedCount, errorCount) = statusCounts
                val visibleFilters = remember(errorCount, flowTransfers.size) {
                    DownloadFilter.entries.filter {
                        (it != DownloadFilter.ERROR || errorCount > 0) &&
                            (it != DownloadFilter.FLOW || flowTransfers.isNotEmpty())
                    }
                }
                val filterLabels = remember(visibleFilters, items.size, activeCount, completedCount, errorCount, flowTransfers.size, strings) {
                    visibleFilters.map { entry ->
                        when (entry) {
                            DownloadFilter.ALL -> "${strings.filterAll} (${items.size + flowTransfers.size})"
                            DownloadFilter.ACTIVE -> if (activeCount > 0) "${strings.filterActive} ($activeCount)" else strings.filterActive
                            DownloadFilter.COMPLETED -> if (completedCount > 0) "${strings.filterCompleted} ($completedCount)" else strings.filterCompleted
                            DownloadFilter.ERROR -> "${strings.statusError} ($errorCount)"
                            DownloadFilter.FLOW -> "Flow (${flowTransfers.size})"
                        }
                    }
                }
                val currentFilterIndex = visibleFilters.indexOf(filter).coerceAtLeast(0)
                val activeFilterColor = when (visibleFilters.getOrNull(currentFilterIndex)) {
                    DownloadFilter.ACTIVE -> ArgonTelemetry
                    DownloadFilter.COMPLETED -> ArgonSuccess
                    DownloadFilter.ERROR -> ArgonError
                    DownloadFilter.FLOW -> ArgonAccent
                    else -> ArgonAccent
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SlidingCapsuleTabs(
                        labels = filterLabels,
                        selectedIndex = currentFilterIndex,
                        onSelectIndex = { idx ->
                            visibleFilters.getOrNull(idx)?.let { filter = it }
                        },
                        indicatorColor = activeFilterColor.copy(alpha = 0.14f),
                        indicatorBorderColor = activeFilterColor.copy(alpha = 0.30f),
                        selectedTextColor = activeFilterColor,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!selectionMode && items.size > 1) {
                            Box {
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort",
                                        tint = if (sortOrder != DownloadSort.DEFAULT) ArgonAccent else ArgonTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                val isAr = strings.filterAll == "الكل"
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    containerColor = ArgonSurfaceElevated
                                ) {
                                    listOf(
                                        DownloadSort.DEFAULT to (if (isAr) "الأحدث" else "Default"),
                                        DownloadSort.NAME to (if (isAr) "الاسم" else "Name"),
                                        DownloadSort.SIZE to (if (isAr) "الحجم" else "Size"),
                                        DownloadSort.PROGRESS to (if (isAr) "التقدم" else "Progress"),
                                    ).forEach { (option, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label, color = ArgonTextPrimary) },
                                            trailingIcon = if (sortOrder == option) {
                                                { Icon(Icons.Default.Check, null, tint = ArgonAccent, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                view.performCrispTick()
                                                sortOrder = option
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        val hasDownloading = items.any { it.status.equals("downloading", ignoreCase = true) }
                        if (hasDownloading && !selectionMode) {
                            IconButton(
                                onClick = {
                                    view.performCrispTick()
                                    EngineHolder.pauseAllDownloads()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.Pause,
                                    contentDescription = strings.pauseSelected,
                                    tint = ArgonTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        val hasCleanableFlow = flowTransfers.any {
                            it.status.equals("completed", true) ||
                                it.status.equals("error", true) ||
                                it.status.equals("failed", true) ||
                                it.status.equals("cancelled", true) ||
                                it.status.equals("canceled", true)
                        }
                        if ((completedCount > 0 || hasCleanableFlow) && !selectionMode) {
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
                            if (!selectionMode) {
                                selectedIds = emptySet()
                                selectedFlowIds = emptySet()
                            }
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

        if (selectionMode && (selectedIds.isNotEmpty() || selectedFlowIds.isNotEmpty())) {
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
                        if (selectedIds.isNotEmpty()) {
                            TextButton(onClick = {
                                EngineHolder.batchPause(selectedIds)
                                selectionMode = false
                                selectedIds = emptySet()
                                selectedFlowIds = emptySet()
                            }) { Text(strings.pauseSelected, color = ArgonPrimary) }

                            TextButton(onClick = {
                                EngineHolder.batchResume(selectedIds)
                                selectionMode = false
                                selectedIds = emptySet()
                                selectedFlowIds = emptySet()
                            }) { Text(strings.resumeSelected, color = ArgonPrimary) }
                        }

                        TextButton(onClick = { confirmBatchDelete = true }) {
                            Text(
                                "${strings.deleteSelected} (${selectedIds.size + selectedFlowIds.size})",
                                color = ArgonError
                            )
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
                                label = { Text(localizedCategory(cat, strings), style = MaterialTheme.typography.labelSmall) },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(urlFocusRequester)
                    )
                }
            }
        }

        if (filtered.isEmpty() && filteredFlowTransfers.isEmpty()) {
            item {
                if (items.isEmpty() && flowTransfers.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(ArgonAccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                tint = ArgonAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = strings.noDownloads,
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonTextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
                                    if (!clip.isNullOrBlank()) {
                                        view.performCrispTick()
                                        onUrlChange(clip)
                                    } else {
                                        EngineHolder.showInfo(strings.urlPlaceholder)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArgonAccent,
                                    contentColor = ArgonOnAccent
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.paste, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = { showInAppBrowser = true },
                                border = BorderStroke(1.dp, ArgonBorderStrong),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Public, null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.inAppBrowserTitle, color = ArgonPrimary)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ArgonSurfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = ArgonTextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = strings.noMatches,
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonTextPrimary
                        )
                    }
                }
            }
        } else {
            if (filteredFlowTransfers.isNotEmpty()) {
                items(
                    filteredFlowTransfers,
                    key = { "flow_feed_${it.id}" },
                    contentType = { "flow_transfer_item" }
                ) { tr ->
                    val flowSelected = tr.id in selectedFlowIds
                    FlowTransferFeedCard(
                        transfer = tr,
                        strings = strings,
                        selectionMode = selectionMode,
                        selected = flowSelected,
                        onToggleSelect = {
                            selectedFlowIds = if (flowSelected) selectedFlowIds - tr.id else selectedFlowIds + tr.id
                        },
                        onDismiss = { EngineHolder.dismissFlowTransfer(tr.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
            items(filtered, key = { it.id }, contentType = { "download_item" }) { item ->
                val isSelected = item.id in selectedIds
                DownloadItemCard(
                    item = item,
                    strings = strings,
                    selectionMode = selectionMode,
                    selected = isSelected,
                    modifier = Modifier.animateItem(),
                    onToggleSelect = {
                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                    },
                    onLongPress = {
                        if (selectionMode) {
                            selectedIds = selectedIds + item.id
                        } else {
                            quickActionItem = item
                        }
                    },
                    onOpenDetails = { inspectorItem = item },
                    onOpenQuickActions = { quickActionItem = item }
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

    quickActionItem?.let { current ->
        val latest = items.find { it.id == current.id } ?: current
        QuickActionSheet(
            item = latest,
            strings = strings,
            flowPeers = flowPeers,
            onDismiss = { quickActionItem = null },
            onOpenDetails = {
                quickActionItem = null
                inspectorItem = latest
            },
            onRequestRefreshUrl = {
                quickActionItem = null
                refreshUrlItem = latest
            },
            onOpenFlow = {
                quickActionItem = null
                onOpenFlow()
            }
        )
    }

    inspectorItem?.let { current ->
        val latest = items.find { it.id == current.id } ?: current
        TaskInspectorSheet(
            item = latest,
            strings = strings,
            flowPeers = flowPeers,
            onDismiss = { inspectorItem = null },
            onRequestRefreshUrl = {
                inspectorItem = null
                refreshUrlItem = latest
            },
            onOpenFlow = {
                inspectorItem = null
                onOpenFlow()
            },
            onOpenSettings = {
                inspectorItem = null
                onOpenSettings()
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
            title = { Text("${strings.deleteSelected} (${selectedIds.size + selectedFlowIds.size})", color = ArgonTextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedIds.isNotEmpty()) EngineHolder.batchRemove(selectedIds)
                        if (selectedFlowIds.isNotEmpty()) EngineHolder.dismissFlowTransfers(selectedFlowIds)
                        selectionMode = false
                        selectedIds = emptySet()
                        selectedFlowIds = emptySet()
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
                view.performCrispTick()
                mediaTab = tab
                selectedFormatId = null
            },
            onSelectFormat = { fmtId ->
                view.performCrispTick()
                selectedFormatId = fmtId
            },
            onDismiss = { showMediaSheet = false },
            onStartDownload = { triggerSubmit() }
        )
    }
}
