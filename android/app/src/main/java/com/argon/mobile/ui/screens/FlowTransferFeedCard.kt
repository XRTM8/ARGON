package com.argon.mobile.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.EngineHolder
import com.argon.mobile.FlowTransferItem
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonBidi
import com.argon.mobile.ui.components.performCrispTick
import com.argon.mobile.ui.theme.*

@Composable
internal fun FlowTransferFeedCard(
    transfer: FlowTransferItem,
    strings: UiStrings,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isAr = strings.filterAll == "الكل"
    val isIncoming = transfer.direction.equals("receive", true) ||
        transfer.direction.equals("in", true) ||
        transfer.direction.equals("incoming", true)
    val isActive = transfer.status.equals("active", true) || transfer.status.equals("pending", true)
    val isCompleted = transfer.status.equals("completed", true)
    val isCancelled = transfer.status.equals("cancelled", true) || transfer.status.equals("canceled", true)
    val isFailed = transfer.status.equals("error", true) || transfer.status.equals("failed", true)

    val statusColor = when {
        isCompleted -> ArgonSuccess
        isFailed -> ArgonError
        isCancelled -> ArgonWarning
        isActive -> ArgonTelemetry
        else -> ArgonTextSecondary
    }
    val statusBadge = when {
        isCompleted -> if (isAr) "مكتمل" else "Done"
        isFailed -> if (isAr) "فشل" else "Failed"
        isCancelled -> if (isAr) "ملغى" else "Cancelled"
        else -> null
    }
    val rawProgress = if (transfer.total > 0L) {
        (transfer.bytes.toFloat() / transfer.total.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 200),
        label = "flowTransferProgress"
    )

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        border = when {
            selected -> BorderStroke(1.5.dp, ArgonAccent)
            isActive -> BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.30f))
            isFailed -> BorderStroke(1.dp, ArgonError.copy(alpha = 0.28f))
            else -> ArgonObsidianBorder
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isActive) argonTintedCardBrush(ArgonTelemetry, 0.05f) else ArgonObsidianCardBrush
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ArgonAccent,
                            checkmarkColor = ArgonOnAccent,
                            uncheckedColor = ArgonTextMuted
                        ),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                    color = ArgonAccentSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.25f))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (isIncoming) {
                                Icons.AutoMirrored.Filled.CallReceived
                            } else {
                                Icons.AutoMirrored.Filled.CallMade
                            },
                            contentDescription = null,
                            tint = ArgonAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ArgonBidi.middleEllipsizeFilename(transfer.name, 26),
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (selectionMode) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ArgonAccent,
                            checkmarkColor = ArgonOnAccent,
                            uncheckedColor = ArgonTextMuted
                        ),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                            color = ArgonAccentSoft,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Default.WifiTethering,
                                    contentDescription = null,
                                    tint = ArgonAccent,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "Flow",
                                    style = TextStyle(
                                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ArgonAccent
                                )
                            }
                        }
                    }

                    val sizeStr = if (transfer.total > 0L) {
                        "${formatBytes(transfer.bytes)} / ${formatBytes(transfer.total)}"
                    } else if (transfer.bytes > 0L) {
                        formatBytes(transfer.bytes)
                    } else ""
                    val speedStr = if (isActive && transfer.speed > 0.0) {
                        "${formatBytes(transfer.speed.toLong())}/s"
                    } else ""
                    val metaLtr = listOf(sizeStr, speedStr)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = transfer.peerName,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (statusBadge != null) {
                            Text("•", style = MaterialTheme.typography.bodySmall, color = ArgonTextMuted)
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                        if (metaLtr.isNotBlank()) {
                            Text("•", style = MaterialTheme.typography.bodySmall, color = ArgonTextMuted)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = ArgonBidi.isolateLtr(metaLtr),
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

                    transfer.exported?.let { exp ->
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

                when {
                    isActive -> {
                        IconButton(
                            onClick = {
                                view.performCrispTick()
                                EngineHolder.cancelFlowTransfer(transfer.id)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = strings.cancel,
                                tint = ArgonTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    transfer.exported?.uri != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    view.performCrispTick()
                                    EngineHolder.openExported(transfer.exported)
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = strings.openFile,
                                    tint = ArgonAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    view.performCrispTick()
                                    EngineHolder.shareExported(transfer.exported)
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = strings.shareFile,
                                    tint = ArgonTextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            if (!selectionMode) {
                                IconButton(
                                    onClick = {
                                        view.performCrispTick()
                                        onDismiss()
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = if (isAr) "إزالة" else "Remove",
                                        tint = ArgonTextMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        if (!selectionMode) {
                            IconButton(
                                onClick = {
                                    view.performCrispTick()
                                    onDismiss()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = if (isAr) "إزالة" else "Remove",
                                    tint = ArgonTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isActive) {
                if (transfer.total > 0L) {
                    LinearProgressIndicator(
                        progress = { smoothProgress },
                        color = ArgonTelemetry,
                        trackColor = ArgonSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else {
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
}
