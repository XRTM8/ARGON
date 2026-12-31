package com.argon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.argon.core.format.formatSpeed
import com.argon.core.i18n.ArgonStrings
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonSurfaceHover
import com.argon.ui.theme.ArgonText

private val SPEED_LIMIT_PRESETS: List<Long> = listOf(
    0L,
    500L * 1024L,
    1024L * 1024L,
    2L * 1024L * 1024L,
    5L * 1024L * 1024L,
    10L * 1024L * 1024L,
    25L * 1024L * 1024L,
    50L * 1024L * 1024L,
)

private enum class SpeedUnit { KB, MB }

/**
 * Topbar trigger pill + anchored `SpeedLimitPopover`.
 */
@Composable
fun SpeedLimitControl(
    currentLimitBytesPerSec: Long,
    strings: ArgonStrings,
    isArabic: Boolean,
    onApplyLimit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val isLimited = currentLimitBytesPerSec > 0L
    val limitLabel = if (isLimited) {
        formatSpeed(currentLimitBytesPerSec)
    } else {
        if (isArabic) "بلا حد" else "Max"
    }

    Box(modifier = modifier) {
        Surface(
            color = when {
                isLimited || expanded -> ArgonSurface
                hovered -> ArgonSurfaceHover
                else -> ArgonPanel
            },
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                1.dp,
                if (expanded || isLimited) ArgonBorderStrong else ArgonBorder,
            ),
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .hoverable(interactionSource)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) { expanded = !expanded },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = strings.speedLimit,
                    tint = if (isLimited) ArgonPrimary else ArgonMuted,
                    modifier = Modifier.size(14.dp),
                )
                if (isLimited) {
                    ArgonLtrText(
                        text = limitLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ArgonText,
                        fontWeight = FontWeight.Medium,
                    )
                } else {
                    Text(
                        text = limitLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ArgonMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        if (expanded) {
            SpeedLimitPopover(
                currentLimitBytesPerSec = currentLimitBytesPerSec,
                strings = strings,
                onApplyLimit = { bytes ->
                    onApplyLimit(bytes)
                    expanded = false
                },
                onDismiss = { expanded = false },
            )
        }
    }
}

/**
 * Opaque monochrome speed limit popover with segmented `KB/s | MB/s`,
 * borderless number input, and a crisp `2x4` preset grid.
 */
@Composable
fun SpeedLimitPopover(
    currentLimitBytesPerSec: Long,
    strings: ArgonStrings,
    onApplyLimit: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var customUnit by remember(currentLimitBytesPerSec) {
        mutableStateOf(
            if (currentLimitBytesPerSec >= 1024L * 1024L && currentLimitBytesPerSec % (1024L * 1024L) == 0L) {
                SpeedUnit.MB
            } else if (currentLimitBytesPerSec > 0L) {
                SpeedUnit.KB
            } else {
                SpeedUnit.MB
            },
        )
    }
    var customValue by remember(currentLimitBytesPerSec) {
        val text = when {
            currentLimitBytesPerSec <= 0L -> ""
            currentLimitBytesPerSec >= 1024L * 1024L && currentLimitBytesPerSec % (1024L * 1024L) == 0L ->
                (currentLimitBytesPerSec / (1024L * 1024L)).toString()
            else -> (currentLimitBytesPerSec / 1024L).coerceAtLeast(1L).toString()
        }
        mutableStateOf(text)
    }
    val focusRequester = remember { FocusRequester() }

    fun submitCustom() {
        val trimmed = customValue.trim()
        val parsed = trimmed.toDoubleOrNull()
        if (trimmed.isEmpty() || parsed == null || !parsed.isFinite() || parsed <= 0.0) {
            onApplyLimit(0L)
            return
        }
        val multiplier = if (customUnit == SpeedUnit.MB) 1024.0 * 1024.0 else 1024.0
        onApplyLimit((parsed * multiplier).toLong().coerceAtLeast(0L))
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val badgeLabel = if (currentLimitBytesPerSec > 0L) {
        formatSpeed(currentLimitBytesPerSec)
    } else {
        strings.unlimited
    }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, 42),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            color = ArgonPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ArgonBorderStrong),
            shadowElevation = 12.dp,
            modifier = Modifier
                .width(304.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                },
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.speedLimit,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonText,
                    )
                    Surface(
                        color = ArgonSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ArgonBorder),
                    ) {
                        if (currentLimitBytesPerSec > 0L) {
                            ArgonLtrText(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArgonMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        } else {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArgonMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Segmented KB/s | MB/s + borderless numeric input + Apply
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ArgonInput)
                                .border(1.dp, ArgonBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (customValue.isEmpty()) {
                                    Text(
                                        text = "0 = ∞",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ArgonSubtle,
                                    )
                                }
                                BasicTextField(
                                    value = customValue,
                                    onValueChange = { next ->
                                        if (next.all { it.isDigit() || it == '.' }) {
                                            customValue = next
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = ArgonText,
                                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                        fontFamily = MaterialTheme.typography.bodySmall.fontFamily,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    cursorBrush = SolidColor(ArgonPrimary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitCustom() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester),
                                )
                            }

                            // Segmented KB/s | MB/s
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ArgonPanel)
                                    .border(1.dp, ArgonBorder, RoundedCornerShape(6.dp))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                SpeedUnit.entries.forEach { unit ->
                                    val active = customUnit == unit
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (active) ArgonSurface else ArgonPanel)
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { customUnit = unit }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    ) {
                                        ArgonLtrText(
                                            text = if (unit == SpeedUnit.KB) "KB/s" else "MB/s",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (active) ArgonText else ArgonMuted,
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = ArgonPrimary,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { submitCustom() },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = strings.apply,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ArgonOnPrimary,
                                )
                            }
                        }
                    }
                }

                // 2x4 preset grid
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SPEED_LIMIT_PRESETS.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = currentLimitBytesPerSec == preset
                                val presetInteraction = remember { MutableInteractionSource() }
                                val presetHovered by presetInteraction.collectIsHoveredAsState()

                                Surface(
                                    color = when {
                                        selected -> ArgonSurface
                                        presetHovered -> ArgonSurfaceHover
                                        else -> ArgonInput
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) ArgonBorderStrong else ArgonBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .hoverable(presetInteraction)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable(
                                            interactionSource = presetInteraction,
                                            indication = null,
                                        ) { onApplyLimit(preset) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = ArgonPrimary,
                                                modifier = Modifier
                                                    .padding(end = 4.dp)
                                                    .size(13.dp),
                                            )
                                        }
                                        if (preset == 0L) {
                                            Text(
                                                text = strings.unlimited,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) ArgonText else ArgonMuted,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                            )
                                        } else {
                                            ArgonLtrText(
                                                text = formatSpeed(preset),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) ArgonText else ArgonMuted,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
