package com.argon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.argon.core.i18n.ArgonStrings
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonSurfaceHover
import com.argon.ui.theme.ArgonText

@Immutable
data class CommandPaletteItem(
    val id: String,
    val group: String,
    val label: String,
    val icon: ImageVector,
    val shortcut: String? = null,
    val onExecute: () -> Unit,
)

/**
 * Monochrome desktop Command Palette (`Ctrl+K`) with keyboard navigation
 * (`ArrowUp`, `ArrowDown`, `Enter`, `Escape`) and footer keycap hints.
 */
@Composable
fun CommandPalette(
    open: Boolean,
    items: List<CommandPaletteItem>,
    strings: ArgonStrings,
    isArabic: Boolean,
    onDismiss: () -> Unit,
) {
    if (!open) return

    var query by remember { mutableStateOf("") }
    var activeIndex by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val filtered = remember(items, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) items
        else items.filter {
            it.label.lowercase().contains(needle) || it.group.lowercase().contains(needle)
        }
    }

    LaunchedEffect(Unit) {
        query = ""
        activeIndex = 0
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(activeIndex, filtered.size) {
        if (filtered.isNotEmpty()) {
            val safe = activeIndex.coerceIn(0, filtered.lastIndex)
            runCatching { listState.animateScrollToItem(safe) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = ArgonPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ArgonBorderStrong),
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            onDismiss()
                            true
                        }
                        Key.DirectionDown -> {
                            if (filtered.isNotEmpty()) {
                                activeIndex = (activeIndex + 1).coerceAtMost(filtered.lastIndex)
                            }
                            true
                        }
                        Key.DirectionUp -> {
                            if (filtered.isNotEmpty()) {
                                activeIndex = (activeIndex - 1).coerceAtLeast(0)
                            }
                            true
                        }
                        Key.Enter -> {
                            val selected = filtered.getOrNull(activeIndex)
                            if (selected != null) {
                                selected.onExecute()
                                onDismiss()
                            }
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Column {
                // Search header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ArgonMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = strings.commandPalettePlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ArgonSubtle,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                activeIndex = 0
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = ArgonText,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                            ),
                            cursorBrush = SolidColor(ArgonPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    ArgonKeycap(label = "ESC")
                }

                HorizontalDivider(thickness = 1.dp, color = ArgonBorder)

                // Command list
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.noMatches,
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonSubtle,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(
                            items = filtered,
                            key = { _, item -> item.id },
                        ) { idx, item ->
                            val showHeader = idx == 0 || filtered[idx - 1].group != item.group
                            if (showHeader) {
                                Text(
                                    text = item.group,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArgonSubtle,
                                    modifier = Modifier.padding(
                                        start = 10.dp,
                                        end = 10.dp,
                                        top = if (idx == 0) 4.dp else 10.dp,
                                        bottom = 4.dp,
                                    ),
                                )
                            }

                            val focused = idx == activeIndex
                            val interactionSource = remember { MutableInteractionSource() }
                            val hovered by interactionSource.collectIsHoveredAsState()

                            LaunchedEffect(hovered) {
                                if (hovered) activeIndex = idx
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            focused -> ArgonSurface
                                            hovered -> ArgonSurfaceHover
                                            else -> ArgonPanel
                                        },
                                    )
                                    .hoverable(interactionSource)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                    ) {
                                        item.onExecute()
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = if (focused) ArgonPrimary else ArgonMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (focused) ArgonText else ArgonMuted,
                                        maxLines = 1,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!item.shortcut.isNullOrBlank()) {
                                        ArgonKeycap(label = item.shortcut)
                                    }
                                    if (focused) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                                            contentDescription = null,
                                            tint = ArgonSubtle,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = ArgonBorder)

                // Footer key hints
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PaletteHint(keyLabel = "↑↓", text = if (isArabic) "للتنقل" else "Navigate")
                    PaletteHint(keyLabel = "Enter", text = if (isArabic) "للتنفيذ" else "Run")
                    PaletteHint(keyLabel = "Esc", text = if (isArabic) "للإغلاق" else "Close")
                }
            }
        }
    }
}

@Composable
private fun PaletteHint(keyLabel: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ArgonKeycap(label = keyLabel)
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ArgonSubtle,
        )
    }
}
