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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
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


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadItemCard(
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
        isDownloading -> argonTintedCardBrush(ArgonTelemetry, 0.06f)
        else -> ArgonObsidianCardBrush
    }

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        border = when {
            selected -> BorderStroke(1.dp, ArgonAccent)
            isError -> BorderStroke(1.dp, ArgonError.copy(alpha = 0.28f))
            isDownloading -> BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.28f))
            else -> ArgonObsidianBorder
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onOpenDetails() },
                onLongClick = onLongPress
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (selected) ArgonAccent else ArgonBorder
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
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = ext,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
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
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            color = ArgonError.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = item.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArgonError.copy(alpha = 0.92f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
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
                    color = when {
                        isError -> ArgonError
                        isPaused -> ArgonWarning
                        else -> ArgonTelemetry
                    },
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            } else if (isDownloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    color = ArgonTelemetry,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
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
