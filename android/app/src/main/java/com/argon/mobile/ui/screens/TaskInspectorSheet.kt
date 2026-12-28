package com.argon.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskInspectorSheet(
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

            DetailRow(strings.statusLabel, localizedStatus(item.status, strings))
            if (item.totalBytes > 0) {
                DetailRow(strings.sizeLabel, "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}")
            }
            if (item.chunksCount > 1) {
                DetailRow(strings.segmentsProgress, "${item.completedChunks} / ${item.chunksCount}")
            }
            if (item.etaSeconds > 0) {
                DetailRow(strings.etaLabel, formatEta(item.etaSeconds))
            }
            if (!item.mediaQuality.isNullOrBlank()) {
                DetailRow(strings.qualityLabel, item.mediaQuality)
            }
            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ArgonError
                )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = item.originalUrl.ifBlank { item.url },
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.checksumVerified == true) {
                Text(strings.hashVerified, style = MaterialTheme.typography.labelMedium, color = ArgonSuccess)
            } else if (item.checksumVerified == false) {
                Text(strings.hashMismatch, style = MaterialTheme.typography.labelMedium, color = ArgonError)
            }
            if (!item.checksumActual.isNullOrBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "SHA-256: ${item.checksumActual}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonTextSecondary
                    )
                }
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
internal fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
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
