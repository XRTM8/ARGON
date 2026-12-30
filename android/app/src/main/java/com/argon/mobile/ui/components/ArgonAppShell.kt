package com.argon.mobile.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.argon.mobile.EngineHolder
import com.argon.mobile.EngineUiState
import com.argon.mobile.MainActivity
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.screens.DownloadsScreen
import com.argon.mobile.ui.screens.FlowScreen
import com.argon.mobile.ui.screens.SettingsScreen
import com.argon.mobile.ui.screens.formatBytes
import com.argon.mobile.ui.stringsFor
import com.argon.mobile.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ArgonAppShell(state: EngineUiState, shortcutEvent: Pair<Long, String>? = null) {
    val strings = remember(state.lang) { stringsFor(state.lang) }
    var currentTab by remember { mutableStateOf(ArgonTab.DOWNLOADS) }
    var urlInput by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    val downloadsListState = rememberLazyListState()
    val flowListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    LaunchedEffect(shortcutEvent) {
        when (shortcutEvent?.second) {
            MainActivity.ACTION_PASTE_DOWNLOAD -> currentTab = ArgonTab.DOWNLOADS
            MainActivity.ACTION_OPEN_FLOW -> currentTab = ArgonTab.FLOW
        }
    }

    LaunchedEffect(state.pendingSharedUrl) {
        state.pendingSharedUrl?.let { url ->
            urlInput = url
            currentTab = ArgonTab.DOWNLOADS
            EngineHolder.setPendingSharedUrl(null)
        }
    }

    LaunchedEffect(state.pendingSharedFiles) {
        if (state.pendingSharedFiles.isNotEmpty()) {
            currentTab = ArgonTab.FLOW
        }
    }

    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    Surface(
        color = ArgonBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                val activeItems = remember(state.downloads) {
                    state.downloads.filter { it.status.equals("Downloading", ignoreCase = true) }
                }
                CompactHeader(
                    initialized = state.initialized,
                    activeDownloads = activeItems.size,
                    totalSpeedBps = activeItems.sumOf { it.speedBytesPerSec },
                    strings = strings
                )

                val bannerText = state.error ?: state.infoMessage
                val bannerIsError = state.error != null
                AnimatedVisibility(
                    visible = bannerText != null,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(150)) + shrinkVertically()
                ) {
                    if (bannerText != null) {
                        StatusBanner(
                            text = bannerText,
                            isError = bannerIsError,
                            dismissLabel = strings.dismiss,
                            onDismiss = { EngineHolder.clearMessages() }
                        )
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    animationSpec = tween(180),
                    label = "tabCrossfade",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        ArgonTab.DOWNLOADS -> DownloadsScreen(
                            items = state.downloads,
                            strings = strings,
                            urlInput = urlInput,
                            probingMedia = state.probingMedia,
                            mediaProbe = state.mediaProbe,
                            mediaProbeError = state.mediaProbeError,
                            listState = downloadsListState,
                            onUrlChange = { next ->
                                urlInput = next
                                if (next.isBlank()) {
                                    EngineHolder.clearMediaProbe()
                                }
                            },
                            onStartDownload = { url, mediaInfoJson ->
                                EngineHolder.addDownload(url = url, mediaInfoJson = mediaInfoJson)
                                urlInput = ""
                            }
                        )
                        ArgonTab.FLOW -> FlowScreen(
                            state = state,
                            strings = strings,
                            listState = flowListState
                        )
                        ArgonTab.SETTINGS -> SettingsScreen(
                            state = state,
                            strings = strings,
                            listState = settingsListState
                        )
                    }
                }
            }

            FloatingNavBar(
                currentTab = currentTab,
                strings = strings,
                flowBadgeCount = state.flowPairings.size + state.flowIncoming.size,
                settingsUpdateBadge = state.availableUpdate != null,
                onSelectTab = { currentTab = it },
                onReselectTab = { tab ->
                    val target = when (tab) {
                        ArgonTab.DOWNLOADS -> downloadsListState
                        ArgonTab.FLOW -> flowListState
                        ArgonTab.SETTINGS -> settingsListState
                    }
                    coroutineScope.launch {
                        if (target.firstVisibleItemIndex > 0 || target.firstVisibleItemScrollOffset > 0) {
                            target.animateScrollToItem(0)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun CompactHeader(
    initialized: Boolean,
    activeDownloads: Int,
    totalSpeedBps: Double,
    strings: UiStrings,
) {
    val showStatus = !initialized || activeDownloads > 0
    val dotColor = if (!initialized) ArgonWarning else ArgonTelemetry
    val statusText = when {
        !initialized -> strings.startingEngine
        totalSpeedBps > 0 -> {
            val rate = ArgonBidi.isolateLtr("${formatBytes(totalSpeedBps.toLong())}/s")
            "$activeDownloads • $rate"
        }
        else -> "$activeDownloads ${strings.filterActive}"
    }
    val speedHistory = remember { mutableStateListOf<Float>() }
    LaunchedEffect(activeDownloads, totalSpeedBps) {
        if (activeDownloads > 0) {
            speedHistory.add(totalSpeedBps.toFloat().coerceAtLeast(0f))
            if (speedHistory.size > 20) speedHistory.removeAt(0)
        } else if (speedHistory.isNotEmpty()) {
            speedHistory.clear()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = ArgonAccentSoft,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.28f)),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ArgonMark(size = 19.dp)
                }
            }
            Text(
                text = "ARGON",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ArgonTextPrimary
            )
        }

        AnimatedVisibility(
            visible = showStatus,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f)
        ) {
            Surface(
                color = if (activeDownloads > 0) ArgonTelemetry.copy(alpha = 0.12f) else ArgonSurfaceVariant,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.dp,
                    if (activeDownloads > 0) ArgonTelemetry.copy(alpha = 0.28f) else ArgonBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    if (activeDownloads > 0 && speedHistory.size >= 2) {
                        val telemetryColor = ArgonTelemetry
                        Canvas(modifier = Modifier.size(width = 32.dp, height = 12.dp)) {
                            val maxVal = (speedHistory.maxOrNull() ?: 1f).coerceAtLeast(1f)
                            val stepX = size.width / (speedHistory.size - 1).coerceAtLeast(1)
                            val path = Path()
                            speedHistory.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val y = size.height - (v / maxVal) * size.height
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                color = telemetryColor,
                                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    isError: Boolean,
    dismissLabel: String,
    onDismiss: () -> Unit,
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        border = if (isError) BorderStroke(1.dp, ArgonError.copy(alpha = 0.35f)) else ArgonObsidianBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isError) argonTintedCardBrush(ArgonError, 0.06f) else ArgonObsidianCardBrush
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) ArgonError else ArgonTextPrimary
            )
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = ArgonAccent)
            }
        }
    }
}
