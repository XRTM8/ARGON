package com.argon.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.FlowPeerItem
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonBidi
import com.argon.mobile.ui.components.ErrorDiagnostics
import com.argon.mobile.ui.components.performCrispTick
import com.argon.mobile.ui.theme.ArgonAccent
import com.argon.mobile.ui.theme.ArgonOnAccent
import com.argon.mobile.ui.theme.ArgonBorder
import com.argon.mobile.ui.theme.ArgonBorderStrong
import com.argon.mobile.ui.theme.ArgonError
import com.argon.mobile.ui.theme.ArgonObsidianBorder
import com.argon.mobile.ui.theme.ArgonPrimary
import com.argon.mobile.ui.theme.ArgonSuccess
import com.argon.mobile.ui.theme.ArgonSurface
import com.argon.mobile.ui.theme.ArgonSurfaceVariant
import com.argon.mobile.ui.theme.ArgonTelemetry
import com.argon.mobile.ui.theme.ArgonTextPrimary
import com.argon.mobile.ui.theme.ArgonTextSecondary
import com.argon.mobile.ui.theme.ArgonWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickActionSheet(
    item: DownloadItem,
    strings: UiStrings,
    flowPeers: List<FlowPeerItem> = emptyList(),
    onDismiss: () -> Unit,
    onOpenDetails: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
    onOpenFlow: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    var confirmingDelete by remember { mutableStateOf(false) }
    var showPeerPicker by remember { mutableStateOf(false) }
    var selectedPeerIds by remember { mutableStateOf(setOf<String>()) }
    val readyPeers = remember(flowPeers) { flowPeers.filter { it.trusted && it.online } }
    val isAr = strings.filterAll == "الكل"

    val ext = item.filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    val isError = item.status.equals("error", ignoreCase = true)
    val isPaused = item.status.equals("paused", ignoreCase = true)
    val isDownloading = item.status.equals("downloading", ignoreCase = true)
    val statusColor = when {
        isCompleted -> ArgonSuccess
        isError -> ArgonError
        isPaused -> ArgonWarning
        isDownloading -> ArgonTelemetry
        else -> ArgonTextSecondary
    }
    val fileIcon = when (ext) {
        "MP4", "MKV", "WEBM", "MOV", "AVI" -> Icons.Default.Videocam
        "M4A", "MP3", "FLAC", "OGG", "WAV", "AAC", "OPUS" -> Icons.Default.Audiotrack
        "JPG", "JPEG", "PNG", "WEBP", "GIF" -> Icons.Default.Image
        "ZIP", "RAR", "7Z", "TAR", "GZ" -> Icons.Default.FolderZip
        "APK" -> Icons.Default.Android
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
    val sizeMeta = if (item.totalBytes > 0) {
        "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
    } else if (item.downloadedBytes > 0) {
        formatBytes(item.downloadedBytes)
    } else ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ArgonBorderStrong) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // File-type icon badge header + metadata chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.25f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(fileIcon, contentDescription = ext, tint = statusColor, modifier = Modifier.size(18.dp))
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = item.filename,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = ArgonSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = ArgonObsidianBorder
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            val meta = listOf(localizedStatus(item.status, strings), sizeMeta)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            Text(
                                text = ArgonBidi.isolateLtr(meta),
                                style = TextStyle(
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ArgonTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            val exp = item.exported
            val expUri = exp?.uri
            if (isCompleted && exp != null && expUri != null) {
                QuickActionPillRow(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    label = strings.openFile,
                    tint = ArgonAccent,
                    onClick = {
                        view.performCrispTick()
                        onDismiss()
                        EngineHolder.openExported(exp)
                    }
                )
                QuickActionPillRow(
                    icon = Icons.Default.Share,
                    label = strings.shareFile,
                    tint = ArgonPrimary,
                    onClick = {
                        view.performCrispTick()
                        onDismiss()
                        EngineHolder.shareExported(exp)
                    }
                )
                QuickActionPillRow(
                    icon = Icons.AutoMirrored.Filled.Send,
                    label = if (isAr) "إرسال عبر Flow" else "Send via Flow",
                    tint = ArgonTelemetry,
                    borderColor = ArgonTelemetry.copy(alpha = 0.28f),
                    onClick = {
                        view.performCrispTick()
                        when (readyPeers.size) {
                            0 -> {
                                onDismiss()
                                onOpenFlow()
                            }
                            1 -> {
                                val peer = readyPeers.first()
                                EngineHolder.sendFilesFromUris(peer.id, listOf(expUri))
                                EngineHolder.showInfo(
                                    if (isAr) "جاري الإرسال إلى ${peer.name}" else "Sending to ${peer.name}"
                                )
                                onDismiss()
                            }
                            else -> showPeerPicker = !showPeerPicker
                        }
                    }
                )
                if (showPeerPicker && readyPeers.size > 1) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        readyPeers.forEach { peer ->
                            val checked = peer.id in selectedPeerIds
                            Surface(
                                color = if (checked) ArgonAccent.copy(alpha = 0.10f) else ArgonSurfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (checked) ArgonAccent.copy(alpha = 0.35f) else ArgonBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        view.performCrispTick()
                                        selectedPeerIds = if (checked) selectedPeerIds - peer.id else selectedPeerIds + peer.id
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            view.performCrispTick()
                                            selectedPeerIds = if (it) selectedPeerIds + peer.id else selectedPeerIds - peer.id
                                        }
                                    )
                                    Icon(
                                        ErrorDiagnostics.inferPeerIcon(peer.name),
                                        contentDescription = null,
                                        tint = if (checked) ArgonAccent else ArgonTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = peer.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ArgonTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Button(
                            enabled = selectedPeerIds.isNotEmpty(),
                            onClick = {
                                val targets = readyPeers.filter { it.id in selectedPeerIds }
                                view.performCrispTick()
                                targets.forEach { peer ->
                                    EngineHolder.sendFilesFromUris(peer.id, listOf(expUri))
                                }
                                EngineHolder.showInfo(
                                    if (isAr) "تم بدء الإرسال إلى ${targets.size} جهاز" else "Sending to ${targets.size} device(s)"
                                )
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArgonTelemetry,
                                contentColor = ArgonOnAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isAr) "إرسال إلى المحدد (${selectedPeerIds.size})"
                                else "Send to selected (${selectedPeerIds.size})",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            QuickActionPillRow(
                icon = Icons.Default.ContentCopy,
                label = strings.copy,
                tint = ArgonPrimary,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", item.originalUrl.ifBlank { item.url }))
                    view.performCrispTick()
                    EngineHolder.showInfo(strings.copied)
                    onDismiss()
                }
            )

            if (!isCompleted) {
                QuickActionPillRow(
                    icon = Icons.Default.Refresh,
                    label = strings.refreshUrl,
                    tint = ArgonPrimary,
                    onClick = {
                        view.performCrispTick()
                        onDismiss()
                        onRequestRefreshUrl()
                    }
                )
            }

            QuickActionPillRow(
                icon = Icons.Default.Info,
                label = strings.taskDetails,
                tint = ArgonPrimary,
                onClick = {
                    view.performCrispTick()
                    onDismiss()
                    onOpenDetails()
                }
            )

            if (confirmingDelete) {
                Surface(
                    color = ArgonError.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ArgonError.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.deleteSelected,
                            style = MaterialTheme.typography.labelLarge,
                            color = ArgonError,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { confirmingDelete = false },
                            border = BorderStroke(1.dp, ArgonBorderStrong),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(strings.cancel, color = ArgonTextSecondary)
                        }
                        Button(
                            onClick = {
                                view.performCrispTick()
                                onDismiss()
                                EngineHolder.removeDownload(item.id)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArgonError,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(strings.confirm)
                        }
                    }
                }
            } else {
                QuickActionPillRow(
                    icon = Icons.Default.Delete,
                    label = strings.deleteSelected,
                    tint = ArgonError,
                    borderColor = ArgonError.copy(alpha = 0.25f),
                    onClick = {
                        view.performCrispTick()
                        confirmingDelete = true
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun QuickActionPillRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    borderColor: Color = ArgonBorder,
    onClick: () -> Unit,
) {
    Surface(
        color = ArgonSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (tint == ArgonError) ArgonError else ArgonTextPrimary
            )
        }
    }
}
