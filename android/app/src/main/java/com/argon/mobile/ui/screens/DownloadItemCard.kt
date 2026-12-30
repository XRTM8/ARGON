package com.argon.mobile.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonBidi
import com.argon.mobile.ui.components.performCrispTick
import com.argon.mobile.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadItemCard(
    item: DownloadItem,
    strings: UiStrings,
    selectionMode: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onOpenDetails: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "cardPressScale"
    )
    var menuExpanded by remember { mutableStateOf(false) }

    val ext = item.filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val isDownloading = item.status.equals("downloading", ignoreCase = true)
    val isPaused = item.status.equals("paused", ignoreCase = true)
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    val isError = item.status.equals("error", ignoreCase = true)
    val statusLabel = localizedStatus(item.status, strings)
    val statusColor = when {
        isCompleted -> ArgonSuccess
        isError -> ArgonError
        isPaused -> ArgonWarning
        isDownloading -> ArgonTelemetry
        else -> ArgonTextSecondary
    }

    val cardBrush = when {
        selected -> argonTintedCardBrush(ArgonAccent, 0.10f)
        isDownloading -> argonTintedCardBrush(ArgonTelemetry, 0.05f)
        else -> ArgonObsidianCardBrush
    }

    val rawProgress = if (item.totalBytes > 0) {
        (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "downloadProgress"
    )

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        border = when {
            selected -> BorderStroke(1.dp, ArgonAccent)
            isError -> BorderStroke(1.dp, ArgonError.copy(alpha = 0.30f))
            isDownloading -> BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.28f))
            else -> ArgonObsidianBorder
        },
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndicationOrNull(),
                onClick = { if (selectionMode) onToggleSelect() else onOpenDetails() },
                onLongClick = {
                    view.performCrispTick()
                    onLongPress()
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (selected) ArgonAccent else ArgonBorderStrong
                    )
                }

                val fileIcon = when (ext) {
                    "MP4", "MKV", "WEBM", "MOV", "AVI" -> Icons.Default.Videocam
                    "M4A", "MP3", "FLAC", "OGG", "WAV", "AAC", "OPUS" -> Icons.Default.Audiotrack
                    "JPG", "JPEG", "PNG", "WEBP", "GIF" -> Icons.Default.Image
                    "ZIP", "RAR", "7Z", "TAR", "GZ" -> Icons.Default.FolderZip
                    "APK" -> Icons.Default.Android
                    else -> Icons.AutoMirrored.Filled.InsertDriveFile
                }

                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.22f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = ext,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = ext,
                            style = TextStyle(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = statusColor
                        )
                    }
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
                                    text = ArgonBidi.isolateLtr(ltrMetrics),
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
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = ArgonError.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = item.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArgonError,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    item.exported?.let { exp ->
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = ArgonBidi.isolateLtr(exp.displayPath),
                                style = MaterialTheme.typography.labelSmall,
                                color = ArgonSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Single primary inline action + compact overflow menu
                if (!selectionMode) {
                    val exp = item.exported
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when {
                            isCompleted && exp?.uri != null -> {
                                IconButton(
                                    onClick = {
                                        view.performCrispTick()
                                        EngineHolder.openExported(exp)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = strings.openFile,
                                        tint = ArgonAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            isDownloading -> {
                                IconButton(
                                    onClick = {
                                        view.performCrispTick()
                                        EngineHolder.pauseDownload(item.id)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Pause,
                                        contentDescription = strings.pauseSelected,
                                        tint = ArgonPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            isError -> {
                                IconButton(
                                    onClick = {
                                        view.performCrispTick()
                                        EngineHolder.restartDownload(item.id)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = strings.retry,
                                        tint = ArgonError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            !isCompleted -> {
                                IconButton(
                                    onClick = {
                                        view.performCrispTick()
                                        EngineHolder.resumeDownload(item.id)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = strings.resumeSelected,
                                        tint = ArgonPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = strings.taskDetails,
                                    tint = ArgonTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = ArgonSurfaceElevated
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.taskDetails, color = ArgonTextPrimary) },
                                    leadingIcon = { Icon(Icons.Default.Info, null, tint = ArgonTextSecondary, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenDetails()
                                    }
                                )
                                if (isCompleted && exp?.uri != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.shareFile, color = ArgonTextPrimary) },
                                        leadingIcon = { Icon(Icons.Default.Share, null, tint = ArgonTextSecondary, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            menuExpanded = false
                                            EngineHolder.shareExported(exp)
                                        }
                                    )
                                }
                                if (!isCompleted) {
                                    DropdownMenuItem(
                                        text = { Text(strings.refreshUrl, color = ArgonTextPrimary) },
                                        leadingIcon = { Icon(Icons.Default.Refresh, null, tint = ArgonTextSecondary, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            menuExpanded = false
                                            onRequestRefreshUrl()
                                        }
                                    )
                                }
                                HorizontalDivider(color = ArgonBorder)
                                DropdownMenuItem(
                                    text = { Text(strings.deleteSelected, color = ArgonError) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = ArgonError, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        menuExpanded = false
                                        EngineHolder.removeDownload(item.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Hairline animated bottom progress bar hugging the card edge
            if (item.totalBytes > 0 && !isCompleted) {
                LinearProgressIndicator(
                    progress = { smoothProgress },
                    color = when {
                        isError -> ArgonError
                        isPaused -> ArgonWarning
                        else -> ArgonTelemetry
                    },
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            } else if (isDownloading) {
                LinearProgressIndicator(
                    color = ArgonTelemetry,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}

@Composable
private fun LocalIndicationOrNull() = ripple()
