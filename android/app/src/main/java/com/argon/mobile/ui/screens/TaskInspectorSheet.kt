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
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.argon.mobile.FlowPeerItem
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonBidi
import com.argon.mobile.ui.components.ErrorDiagnostics
import com.argon.mobile.ui.components.ErrorRecovery
import com.argon.mobile.ui.components.performCrispTick
import com.argon.mobile.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskInspectorSheet(
    item: DownloadItem,
    strings: UiStrings,
    flowPeers: List<FlowPeerItem> = emptyList(),
    onDismiss: () -> Unit,
    onRequestRefreshUrl: () -> Unit,
    onOpenFlow: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isCompleted = item.status.equals("completed", ignoreCase = true)
    var confirmDelete by remember { mutableStateOf(false) }
    var showPeerPicker by remember { mutableStateOf(false) }
    var selectedPeerIds by remember { mutableStateOf(setOf<String>()) }
    val readyPeers = remember(flowPeers) { flowPeers.filter { it.trusted && it.online } }
    val isAr = strings.filterAll == "الكل"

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
                val diagnosis = remember(item.errorMessage, isAr) {
                    ErrorDiagnostics.diagnose(item.errorMessage, isAr)
                }
                Surface(
                    color = ArgonError.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArgonError.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (diagnosis != null) {
                            Text(
                                text = diagnosis.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = ArgonError
                            )
                            Text(
                                text = diagnosis.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary
                            )
                            if (diagnosis.detail != item.errorMessage) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = item.errorMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArgonTextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (diagnosis.recovery != ErrorRecovery.NONE) {
                                TextButton(
                                    onClick = {
                                        view.performCrispTick()
                                        when (diagnosis.recovery) {
                                            ErrorRecovery.REFRESH_URL -> onRequestRefreshUrl()
                                            ErrorRecovery.RETRY -> {
                                                EngineHolder.restartDownload(item.id)
                                                onDismiss()
                                            }
                                            ErrorRecovery.STORAGE -> {
                                                onDismiss()
                                                onOpenSettings()
                                            }
                                            ErrorRecovery.NONE -> Unit
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = diagnosis.actionLabel,
                                        color = ArgonError,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = item.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonError
                            )
                        }
                    }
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

            val expForFlow = item.exported
            if (isCompleted && expForFlow?.uri != null) {
                Button(
                    onClick = {
                        view.performCrispTick()
                        when (readyPeers.size) {
                            0 -> {
                                onDismiss()
                                onOpenFlow()
                            }
                            1 -> {
                                val peer = readyPeers.first()
                                EngineHolder.sendFilesFromUris(peer.id, listOf(expForFlow.uri))
                                EngineHolder.showInfo(
                                    if (isAr) "جاري الإرسال إلى ${peer.name}" else "Sending to ${peer.name}"
                                )
                                onDismiss()
                            }
                            else -> showPeerPicker = !showPeerPicker
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArgonTelemetry.copy(alpha = 0.16f),
                        contentColor = ArgonTelemetry
                    ),
                    border = BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isAr) "إرسال عبر Flow" else "Send via Flow",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (showPeerPicker && readyPeers.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        readyPeers.forEach { peer ->
                            val checked = peer.id in selectedPeerIds
                            OutlinedButton(
                                onClick = {
                                    view.performCrispTick()
                                    selectedPeerIds = if (checked) selectedPeerIds - peer.id else selectedPeerIds + peer.id
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) ArgonAccent.copy(alpha = 0.55f) else ArgonBorderStrong
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            view.performCrispTick()
                                            selectedPeerIds = if (it) selectedPeerIds + peer.id else selectedPeerIds - peer.id
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Icon(
                                        ErrorDiagnostics.inferPeerIcon(peer.name),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (checked) ArgonAccent else ArgonTextSecondary
                                    )
                                    Text(peer.name, color = ArgonTextPrimary, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        Button(
                            enabled = selectedPeerIds.isNotEmpty(),
                            onClick = {
                                val targets = readyPeers.filter { it.id in selectedPeerIds }
                                view.performCrispTick()
                                targets.forEach { peer ->
                                    EngineHolder.sendFilesFromUris(peer.id, listOf(expForFlow.uri))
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
