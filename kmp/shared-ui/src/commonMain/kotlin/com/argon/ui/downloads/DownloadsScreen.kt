package com.argon.ui.downloads

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.argon.core.diagnostics.ErrorDiagnostics
import com.argon.core.format.formatBytes
import com.argon.core.format.formatEta
import com.argon.core.format.formatPercent
import com.argon.core.format.formatSpeed
import com.argon.core.format.middleEllipsizeFilename
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.DownloadFilter
import com.argon.core.model.DownloadStats
import com.argon.core.model.DownloadStatus
import com.argon.core.model.DownloadTask
import com.argon.core.model.FlowSnapshot
import com.argon.core.model.FlowTransfer
import com.argon.core.model.FlowTransferDirection
import com.argon.core.model.FlowTransferStatus
import com.argon.ui.components.ArgonKeycap
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.components.ThroughputSparkline
import com.argon.ui.theme.ArgonBackground
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonSurfaceHover
import com.argon.ui.theme.ArgonText
import com.argon.ui.theme.LocalArgonIsCompact

@Composable
fun QuickAddBar(
    url: String,
    onUrlChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onPaste: () -> Unit,
    strings: ArgonStrings,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
    segments: Int = 8,
    onSegmentsChange: ((Int) -> Unit)? = null,
    expectedSha256: String = "",
    onExpectedSha256Change: ((String) -> Unit)? = null,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    shape = RoundedCornerShape(9.dp),
                    color = ArgonInput,
                    border = BorderStroke(1.dp, ArgonBorder),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = ArgonSubtle,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (url.isEmpty()) {
                                Text(
                                    text = strings.urlPlaceholder,
                                    color = ArgonSubtle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = url,
                                onValueChange = onUrlChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = ArgonText,
                                    fontFeatureSettings = "tnum",
                                ),
                                cursorBrush = SolidColor(ArgonPrimary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { if (url.isNotBlank()) onSubmit() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (url.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = strings.cancel,
                                tint = ArgonSubtle,
                                modifier = Modifier
                                    .size(16.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onUrlChange("") },
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onPaste,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ArgonSurface,
                        contentColor = ArgonText,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.paste, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }

                IconButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (showAdvanced) ArgonSurfaceHover else ArgonSurface)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = if (isArabic) "خيارات متقدمة" else "Advanced options",
                        tint = if (showAdvanced) ArgonPrimary else ArgonMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }

                Button(
                    onClick = onSubmit,
                    enabled = url.isNotBlank(),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArgonPrimary,
                        contentColor = ArgonOnPrimary,
                        disabledContainerColor = ArgonSurface,
                        disabledContentColor = ArgonSubtle,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.startDownload, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            if (showAdvanced && (onSegmentsChange != null || onExpectedSha256Change != null)) {
                HorizontalDivider(color = ArgonBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (onSegmentsChange != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = strings.defaultSegmentsLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ArgonMuted,
                            )
                            listOf(1, 4, 8, 16).forEach { count ->
                                val selected = segments == count
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (selected) ArgonPrimary else ArgonSurface,
                                    border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
                                    modifier = Modifier
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onSegmentsChange(count) },
                                ) {
                                    ArgonLtrText(
                                        text = count.toString(),
                                        color = if (selected) ArgonOnPrimary else ArgonText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (onExpectedSha256Change != null) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = ArgonInput,
                            border = BorderStroke(1.dp, ArgonBorder),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                if (expectedSha256.isEmpty()) {
                                    ArgonLtrText(
                                        text = "SHA-256 (optional)",
                                        color = ArgonSubtle,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                BasicTextField(
                                    value = expectedSha256,
                                    onValueChange = onExpectedSha256Change,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.labelMedium.copy(
                                        color = ArgonText,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    cursorBrush = SolidColor(ArgonPrimary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskCard(
    task: DownloadTask,
    selected: Boolean,
    checked: Boolean,
    strings: ArgonStrings,
    isArabic: Boolean,
    onSelect: () -> Unit,
    onToggleCheck: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> ArgonBorderStrong
            isHovered -> ArgonBorderStrong.copy(alpha = 0.7f)
            else -> ArgonBorder
        },
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "taskCardBorder",
    )
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "taskProgress",
    )
    val statusLabel = when (task.status) {
        DownloadStatus.QUEUED -> strings.statusQueued
        DownloadStatus.DOWNLOADING -> strings.statusDownloading
        DownloadStatus.PAUSED -> strings.statusPaused
        DownloadStatus.COMPLETED -> strings.statusCompleted
        DownloadStatus.ERROR -> strings.statusError
        DownloadStatus.CANCELLED -> strings.statusCancelled
    }
    val displayName = remember(task.filename) { middleEllipsizeFilename(task.filename, maxLength = 42) }
    val isError = task.status == DownloadStatus.ERROR

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ArgonSurface else ArgonPanel,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (checked) ArgonPrimary else ArgonSurface)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(onClick = onToggleCheck),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = ArgonOnPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ArgonBorder.copy(alpha = 0.0f)),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = ArgonSurface,
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = if (isError) ArgonDanger else ArgonMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    ArgonLtrText(
                        text = displayName,
                        color = ArgonText,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = statusLabel,
                            color = if (isError) ArgonDanger else ArgonMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                        Text(text = "·", color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                        ArgonLtrText(
                            text = if (task.totalBytes > 0L) {
                                "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
                            } else {
                                formatBytes(task.downloadedBytes)
                            },
                            color = ArgonSubtle,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when (task.status) {
                        DownloadStatus.DOWNLOADING -> {
                            ArgonLtrText(
                                text = formatSpeed(task.speedBytesPerSec),
                                color = ArgonPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(4.dp))
                            ArgonLtrText(
                                text = formatEta(task.etaSeconds, isArabic),
                                color = ArgonSubtle,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Icon(Icons.Outlined.Pause, contentDescription = strings.pause, tint = ArgonText, modifier = Modifier.size(17.dp))
                            }
                        }
                        DownloadStatus.PAUSED, DownloadStatus.QUEUED -> {
                            IconButton(
                                onClick = onResume,
                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = strings.resume, tint = ArgonPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        DownloadStatus.ERROR, DownloadStatus.CANCELLED -> {
                            IconButton(
                                onClick = onRetry,
                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = strings.retry, tint = ArgonText, modifier = Modifier.size(17.dp))
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = strings.statusCompleted,
                                tint = ArgonPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp).size(17.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = ArgonSubtle, modifier = Modifier.size(17.dp))
                    }
                }
            }

            if (task.status != DownloadStatus.COMPLETED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(ArgonSurface),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (isError) ArgonDanger else ArgonPrimary),
                        )
                    }
                    ArgonLtrText(
                        text = "${formatPercent(task.downloadedBytes, task.totalBytes)}%",
                        color = if (isError) ArgonDanger else ArgonSubtle,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
fun FlowTransferFeedCard(
    transfer: FlowTransfer,
    selected: Boolean,
    strings: ArgonStrings,
    isArabic: Boolean,
    onToggleSelect: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = transfer.progress.coerceIn(0f, 1f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "flowTransferProgress",
    )
    val isFailed = transfer.status == FlowTransferStatus.FAILED
    val directionIcon = if (transfer.direction == FlowTransferDirection.SEND) {
        Icons.Outlined.ArrowUpward
    } else {
        Icons.Outlined.ArrowDownward
    }
    val statusText = when (transfer.status) {
        FlowTransferStatus.PENDING -> if (isArabic) "بانتظار القبول" else "Pending"
        FlowTransferStatus.ACTIVE -> if (transfer.direction == FlowTransferDirection.SEND) {
            if (isArabic) "جاري الإرسال" else "Sending"
        } else {
            if (isArabic) "جاري الاستقبال" else "Receiving"
        }
        FlowTransferStatus.COMPLETED -> if (isArabic) "مكتمل" else "Completed"
        FlowTransferStatus.FAILED -> if (isArabic) "فشل" else "Failed"
        FlowTransferStatus.CANCELLED -> if (isArabic) "ملغى" else "Cancelled"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ArgonSurface else ArgonPanel,
        border = BorderStroke(1.dp, if (selected) ArgonBorderStrong else ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (selected) ArgonPrimary else ArgonSurface)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(onClick = onToggleSelect),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = ArgonOnPrimary, modifier = Modifier.size(12.dp))
                    }
                }
                Icon(
                    imageVector = directionIcon,
                    contentDescription = null,
                    tint = if (isFailed) ArgonDanger else ArgonMuted,
                    modifier = Modifier.size(16.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ArgonLtrText(
                        text = middleEllipsizeFilename(transfer.name, maxLength = 34),
                        color = ArgonText,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ArgonLtrText(text = "Flow LAN", color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                        Text("·", color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                        ArgonLtrText(text = transfer.peerName, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                        Text("·", color = ArgonSubtle, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = statusText,
                            color = if (isFailed) ArgonDanger else ArgonMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (transfer.status == FlowTransferStatus.ACTIVE || transfer.status == FlowTransferStatus.PENDING) {
                    ArgonLtrText(
                        text = formatSpeed(transfer.speedBytesPerSec),
                        color = ArgonPrimary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(30.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = strings.cancel, tint = ArgonSubtle, modifier = Modifier.size(15.dp))
                    }
                } else if (transfer.total > 0L) {
                    ArgonLtrText(
                        text = formatBytes(transfer.total),
                        color = ArgonSubtle,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (transfer.status == FlowTransferStatus.ACTIVE && transfer.total > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(ArgonSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(3.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(ArgonPrimary),
                    )
                }
            }
        }
    }
}

/**
 * Persistent desktop summary rail shown when no task is inspected.
 * Intentionally does NOT duplicate the Settings or Add Link buttons.
 */
@Composable
fun DownloadsSummaryRail(
    stats: DownloadStats,
    flowSnapshot: FlowSnapshot,
    globalSpeedLimitBytesPerSec: Long,
    strings: ArgonStrings,
    isArabic: Boolean,
    onOpenFlow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onlinePeers = remember(flowSnapshot.peers) { flowSnapshot.peers.count { it.online } }
    val activeFlowTransfers = remember(flowSnapshot.transfers) {
        flowSnapshot.transfers.count { it.status == FlowTransferStatus.ACTIVE || it.status == FlowTransferStatus.PENDING }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.summaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ArgonMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ArgonLtrText(
                        text = formatSpeed(stats.totalSpeedBytesPerSec),
                        color = ArgonText,
                        style = MaterialTheme.typography.displaySmall,
                    )
                    ArgonLtrText(
                        text = if (globalSpeedLimitBytesPerSec > 0L) formatSpeed(globalSpeedLimitBytesPerSec) else strings.unlimited,
                        color = ArgonSubtle,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                ThroughputSparkline(
                    history = stats.speedHistory,
                    width = 250.dp,
                    height = 42.dp,
                    showBaseline = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            HorizontalDivider(color = ArgonBorder)

            // 2x2 queue stats grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryStatTile(
                        label = strings.filterActive,
                        value = stats.activeCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryStatTile(
                        label = if (isArabic) "بالانتظار" else "Queued",
                        value = stats.queuedCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryStatTile(
                        label = strings.filterCompleted,
                        value = stats.completedCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryStatTile(
                        label = "Flow",
                        value = activeFlowTransfers.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(color = ArgonBorder)

            // Flow LAN anchor card
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ArgonSurface,
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(onClick = onOpenFlow),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (flowSnapshot.enabled) ArgonPrimary else ArgonSubtle),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ArgonLtrText(
                            text = "Flow LAN",
                            color = ArgonText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (flowSnapshot.enabled) {
                                if (isArabic) "$onlinePeers أجهزة متصلة" else "$onlinePeers peers online"
                            } else {
                                strings.flowDisabled
                            },
                            color = ArgonMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = ArgonSubtle,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ArgonSurface,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = label, color = ArgonMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            ArgonLtrText(
                text = value,
                color = ArgonText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun TaskInspector(
    task: DownloadTask,
    strings: ArgonStrings,
    isArabic: Boolean,
    onClose: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onOpenFile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val diagnosis = remember(task.errorMessage, isArabic) {
        ErrorDiagnostics.diagnose(task.errorMessage, isArabic)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = ArgonMuted, modifier = Modifier.size(16.dp))
                    Text(strings.taskDetails, style = MaterialTheme.typography.titleSmall, color = ArgonText)
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = ArgonSubtle, modifier = Modifier.size(16.dp))
                }
            }

            ArgonLtrText(
                text = task.filename,
                color = ArgonText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
            )

            HorizontalDivider(color = ArgonBorder)

            InspectorRow(label = if (isArabic) "الحجم" else "Size", value = "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}")
            InspectorRow(label = if (isArabic) "السرعة" else "Speed", value = formatSpeed(task.speedBytesPerSec))
            InspectorRow(label = if (isArabic) "المتبقي" else "ETA", value = formatEta(task.etaSeconds, isArabic))
            InspectorRow(label = if (isArabic) "الأجزاء" else "Chunks", value = "${task.completedChunks} / ${task.chunksCount}")
            if (task.savePath.isNotBlank()) {
                InspectorRow(label = if (isArabic) "المسار" else "Path", value = task.savePath)
            }
            if (!task.checksumExpected.isNullOrBlank()) {
                val badge = when (task.checksumVerified) {
                    true -> "SHA-256 ✓"
                    false -> "SHA-256 ✕"
                    null -> "SHA-256"
                }
                InspectorRow(label = badge, value = middleEllipsizeFilename(task.checksumExpected!!, 22))
            }

            if (diagnosis != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ArgonDanger.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, ArgonDanger.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(diagnosis.title, color = ArgonDanger, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(diagnosis.detail, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (task.status) {
                    DownloadStatus.DOWNLOADING -> {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier.weight(1f).height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ArgonBorder),
                        ) {
                            Text(strings.pause, color = ArgonText, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    DownloadStatus.PAUSED, DownloadStatus.QUEUED -> {
                        Button(
                            onClick = onResume,
                            modifier = Modifier.weight(1f).height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        ) {
                            Text(strings.resume, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    DownloadStatus.ERROR, DownloadStatus.CANCELLED -> {
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.weight(1f).height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        ) {
                            Text(strings.retry, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        Button(
                            onClick = onOpenFile,
                            modifier = Modifier.weight(1f).height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openFile, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = ArgonDanger, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = ArgonSubtle, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(12.dp))
        ArgonLtrText(
            text = value,
            color = ArgonText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    stats: DownloadStats,
    flowSnapshot: FlowSnapshot,
    visibleFlowTransfers: List<FlowTransfer>,
    selectedFlowIds: Set<String>,
    filter: DownloadFilter,
    searchQuery: String,
    selectedTaskId: String?,
    globalSpeedLimitBytesPerSec: Long,
    strings: ArgonStrings,
    isArabic: Boolean,
    isExpanded: Boolean,
    onFilterChange: (DownloadFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectTask: (String?) -> Unit,
    onAddDownload: (url: String, segments: Int, expectedSha256: String?) -> Unit,
    onPasteFromClipboard: () -> String,
    onPauseTask: (String) -> Unit,
    onResumeTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onToggleFlowTransferSelect: (String) -> Unit,
    onRemoveSelectedFlowTransfers: () -> Unit,
    onClearFinishedFlowTransfers: () -> Unit,
    onCancelFlowTransfer: (String) -> Unit,
    onOpenFlowTab: () -> Unit,
    onOpenFile: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isCompact = LocalArgonIsCompact.current
    var quickUrl by remember { mutableStateOf("") }
    var segments by remember { mutableStateOf(8) }
    var expectedSha256 by remember { mutableStateOf("") }
    var checkedTaskIds by remember { mutableStateOf(setOf<String>()) }

    val filteredTasks by remember(tasks, filter, searchQuery) {
        derivedStateOf {
            val needle = searchQuery.trim().lowercase()
            tasks.filter { task ->
                val matchesFilter = when (filter) {
                    DownloadFilter.ALL -> true
                    DownloadFilter.ACTIVE -> task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED
                    DownloadFilter.PAUSED -> task.status == DownloadStatus.PAUSED
                    DownloadFilter.COMPLETED -> task.status == DownloadStatus.COMPLETED
                    DownloadFilter.ERROR -> task.status == DownloadStatus.ERROR || task.status == DownloadStatus.CANCELLED
                }
                val matchesQuery = needle.isEmpty() ||
                    task.filename.lowercase().contains(needle) ||
                    task.url.lowercase().contains(needle)
                matchesFilter && matchesQuery
            }
        }
    }

    val inspectedTask = remember(tasks, selectedTaskId) {
        tasks.firstOrNull { it.id == selectedTaskId }
    }

    val mainColumn: @Composable (Modifier) -> Unit = { colModifier ->
        Column(
            modifier = colModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickAddBar(
                url = quickUrl,
                onUrlChange = { quickUrl = it },
                onSubmit = {
                    val trimmed = quickUrl.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddDownload(trimmed, segments, expectedSha256.trim().takeIf { it.isNotEmpty() })
                        quickUrl = ""
                        expectedSha256 = ""
                    }
                },
                onPaste = {
                    val pasted = onPasteFromClipboard().trim()
                    if (pasted.isNotEmpty()) quickUrl = pasted
                },
                strings = strings,
                isArabic = isArabic,
                segments = segments,
                onSegmentsChange = { segments = it },
                expectedSha256 = expectedSha256,
                onExpectedSha256Change = { expectedSha256 = it },
            )

            // Filter tabs + search row (wrapContent tabs, no dead full-width stretch)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ArgonPanel,
                    border = BorderStroke(1.dp, ArgonBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val tabs = listOf(
                            DownloadFilter.ALL to strings.filterAll,
                            DownloadFilter.ACTIVE to strings.filterActive,
                            DownloadFilter.PAUSED to strings.filterPaused,
                            DownloadFilter.COMPLETED to strings.filterCompleted,
                            DownloadFilter.ERROR to strings.filterError,
                        )
                        tabs.forEach { (item, label) ->
                            val active = filter == item
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (active) ArgonPrimary else ArgonPanel,
                                modifier = Modifier
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onFilterChange(item) },
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) ArgonOnPrimary else ArgonMuted,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (!isCompact) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ArgonInput,
                            border = BorderStroke(1.dp, ArgonBorder),
                            modifier = Modifier.width(210.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = null, tint = ArgonSubtle, modifier = Modifier.size(15.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = strings.searchPlaceholder,
                                            color = ArgonSubtle,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.labelMedium.copy(color = ArgonText),
                                        cursorBrush = SolidColor(ArgonPrimary),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        if (stats.completedCount > 0) {
                            OutlinedButton(
                                onClick = onClearCompleted,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, ArgonBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Text(strings.clearCompleted, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (checkedTaskIds.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ArgonSurface,
                    border = BorderStroke(1.dp, ArgonBorderStrong),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isArabic) "تم تحديد ${checkedTaskIds.size}" else "${checkedTaskIds.size} selected",
                            color = ArgonText,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    checkedTaskIds.forEach(onDeleteTask)
                                    checkedTaskIds = emptySet()
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ArgonBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text(strings.delete, color = ArgonDanger, style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { checkedTaskIds = emptySet() },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ArgonBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text(strings.cancel, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (filteredTasks.isEmpty() && visibleFlowTransfers.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = ArgonPanel,
                    border = BorderStroke(1.dp, ArgonBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) strings.noMatches else strings.noDownloads,
                            color = ArgonText,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = strings.quickAddHint,
                            color = ArgonSubtle,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(
                            onClick = {
                                val pasted = onPasteFromClipboard().trim()
                                if (pasted.isNotEmpty()) quickUrl = pasted
                            },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ArgonBorder),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = ArgonSurface, contentColor = ArgonText),
                            modifier = Modifier.height(38.dp).pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.paste, style = MaterialTheme.typography.labelLarge)
                        }
                        if (!isCompact) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArgonKeycap("Ctrl+V")
                                ArgonKeycap("Ctrl+N")
                                ArgonKeycap("Ctrl+K")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = if (isCompact) 96.dp else 16.dp),
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            selected = task.id == selectedTaskId,
                            checked = task.id in checkedTaskIds,
                            strings = strings,
                            isArabic = isArabic,
                            onSelect = { onSelectTask(if (selectedTaskId == task.id) null else task.id) },
                            onToggleCheck = {
                                checkedTaskIds = if (task.id in checkedTaskIds) checkedTaskIds - task.id else checkedTaskIds + task.id
                            },
                            onPause = { onPauseTask(task.id) },
                            onResume = { onResumeTask(task.id) },
                            onRetry = { onRetryTask(task.id) },
                            onDelete = { onDeleteTask(task.id) },
                        )
                    }

                    if (visibleFlowTransfers.isNotEmpty()) {
                        item(key = "flow-section-header") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                ArgonLtrText(
                                    text = "Flow LAN",
                                    color = ArgonMuted,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (selectedFlowIds.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = onRemoveSelectedFlowTransfers,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, ArgonBorder),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp),
                                        ) {
                                            Text(strings.removeSelected, color = ArgonDanger, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (visibleFlowTransfers.any { it.isTerminal }) {
                                        OutlinedButton(
                                            onClick = onClearFinishedFlowTransfers,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, ArgonBorder),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp),
                                        ) {
                                            Text(strings.clearFinished, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }

                        items(visibleFlowTransfers, key = { "flow-${it.id}" }) { transfer ->
                            FlowTransferFeedCard(
                                transfer = transfer,
                                selected = transfer.id in selectedFlowIds,
                                strings = strings,
                                isArabic = isArabic,
                                onToggleSelect = { onToggleFlowTransferSelect(transfer.id) },
                                onCancel = { onCancelFlowTransfer(transfer.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth().background(ArgonBackground)) {
        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                mainColumn(Modifier.weight(1f))
                Box(modifier = Modifier.width(290.dp)) {
                    if (inspectedTask != null) {
                        TaskInspector(
                            task = inspectedTask,
                            strings = strings,
                            isArabic = isArabic,
                            onClose = { onSelectTask(null) },
                            onPause = { onPauseTask(inspectedTask.id) },
                            onResume = { onResumeTask(inspectedTask.id) },
                            onRetry = { onRetryTask(inspectedTask.id) },
                            onDelete = { onDeleteTask(inspectedTask.id) },
                            onOpenFile = { onOpenFile(inspectedTask.savePath) },
                        )
                    } else {
                        DownloadsSummaryRail(
                            stats = stats,
                            flowSnapshot = flowSnapshot,
                            globalSpeedLimitBytesPerSec = globalSpeedLimitBytesPerSec,
                            strings = strings,
                            isArabic = isArabic,
                            onOpenFlow = onOpenFlowTab,
                        )
                    }
                }
            }
        } else {
            mainColumn(Modifier.fillMaxWidth())
        }
    }
}
