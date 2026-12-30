package com.argon.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskInspectorSheet(
    item: DownloadItem,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    var confirmDelete by remember { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        view.performCrispTick()
        EngineHolder.showInfo(strings.copied)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ArgonBorderStrong) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.taskDetails, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    item.filename,
                    style = MaterialTheme.typography.titleSmall,
                    color = ArgonAccent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = ArgonSurfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                border = ArgonObsidianBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailRow(strings.statusLabel, localizedStatus(item.status, strings))
                    if (item.totalBytes > 0) {
                        DetailRow(
                            strings.sizeLabel,
                            ArgonBidi.isolateLtr("${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}")
                        )
                    }
                    if (item.chunksCount > 1) {
                        val segProgress = (item.completedChunks.toFloat() / item.chunksCount.toFloat()).coerceIn(0f, 1f)
                        DetailRow(
                            strings.segmentsProgress,
                            ArgonBidi.isolateLtr("${item.completedChunks} / ${item.chunksCount}")
                        )
                        LinearProgressIndicator(
                            progress = { segProgress },
                            color = ArgonTelemetry,
                            trackColor = ArgonSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                    if (item.etaSeconds > 0) {
                        DetailRow(strings.etaLabel, ArgonBidi.isolateLtr(formatEta(item.etaSeconds)))
                    }
                    if (!item.mediaQuality.isNullOrBlank()) {
                        DetailRow(strings.qualityLabel, ArgonBidi.isolateLtr(item.mediaQuality))
                    }
                }
            }

            if (!item.errorMessage.isNullOrBlank()) {
                Surface(
                    color = ArgonError.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArgonError.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ArgonError,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val displayUrl = item.originalUrl.ifBlank { item.url }
            Surface(
                color = ArgonSurfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = displayUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard("URL", displayUrl) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = strings.copy,
                            tint = ArgonTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (item.checksumVerified == true) {
                Text(strings.hashVerified, style = MaterialTheme.typography.labelMedium, color = ArgonSuccess)
            } else if (item.checksumVerified == false) {
                Text(strings.hashMismatch, style = MaterialTheme.typography.labelMedium, color = ArgonError)
            }
            if (!item.checksumActual.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ArgonSurfaceVariant.copy(alpha = 0.45f))
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "SHA-256: ${item.checksumActual}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard("SHA-256", item.checksumActual) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = strings.copy,
                            tint = ArgonTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val exp = item.exported
                if (isCompleted) {
                    OutlinedButton(
                        onClick = { EngineHolder.verifyDownloadHash(item.id) },
                        border = BorderStroke(1.dp, ArgonBorderStrong),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.verifyHash, color = ArgonPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (exp?.uri != null) {
                        OutlinedButton(
                            onClick = { EngineHolder.shareExported(exp) },
                            border = BorderStroke(1.dp, ArgonBorderStrong),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareFile, color = ArgonPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            EngineHolder.restartDownload(item.id)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, ArgonBorderStrong),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.retry, color = ArgonPrimary)
                    }
                    OutlinedButton(
                        onClick = onRequestRefreshUrl,
                        border = BorderStroke(1.dp, ArgonBorderStrong),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.refreshUrl, color = ArgonPrimary)
                    }
                }
            }

            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonError)
                Spacer(Modifier.width(6.dp))
                Text(strings.deleteSelected, color = ArgonError)
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = ArgonSurface,
            title = { Text(strings.deleteSelected, color = ArgonTextPrimary) },
            text = {
                Text(
                    item.filename,
                    style = MaterialTheme.typography.bodySmall,
                    color = ArgonTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        EngineHolder.removeDownload(item.id)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArgonError, contentColor = ArgonTextPrimary)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(strings.cancel, color = ArgonTextSecondary)
                }
            }
        )
    }
}

@Composable
internal fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(value, style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun RefreshUrlDialog(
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
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = newUrl,
                    onValueChange = { newUrl = it },
                    label = { Text(strings.newUrlLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
