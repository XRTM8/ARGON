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
import androidx.compose.ui.graphics.Brush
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.tabDownloads,
                    style = MaterialTheme.typography.titleLarge,
                    color = ArgonTextPrimary
                )
                Text(
                    text = strings.subtitleDownloads,
                    style = MaterialTheme.typography.bodySmall,
                    color = ArgonTextSecondary
                )
            }
        }
        item {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(ArgonAccent.copy(alpha = 0.28f), ArgonBorder)
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(argonTintedCardBrush(ArgonAccent, 0.08f))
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
                                val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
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
                                color = if (selected) ArgonAccentSoft else ArgonSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ArgonAccent.copy(alpha = 0.35f) else ArgonBorder
                                ),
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
                                    color = if (selected) ArgonAccent else ArgonTextSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasDownloading = items.any { it.status.equals("downloading", ignoreCase = true) }
                        if (hasDownloading && !selectionMode) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                    val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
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
