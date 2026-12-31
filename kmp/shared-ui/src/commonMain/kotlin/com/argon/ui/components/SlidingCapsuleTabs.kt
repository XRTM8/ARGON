package com.argon.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonSidebar
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import kotlin.math.roundToInt

/**
 * Monochrome animated capsule tabs.
 * Defaults to `wrapContentWidth()` so tab strips never stretch across dead space.
 */
@Composable
fun SlidingCapsuleTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    fillWidth: Boolean = false,
    containerColor: Color = ArgonSidebar,
    indicatorColor: Color = ArgonSurface,
    indicatorBorderColor: Color = ArgonBorderStrong,
    selectedTextColor: Color = ArgonText,
) {
    if (labels.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)
    val density = LocalDensity.current

    val itemOffsets = remember(labels) { mutableStateMapOf<Int, Float>() }
    val itemWidths = remember(labels) { mutableStateMapOf<Int, Int>() }

    val targetOffsetPx = itemOffsets[safeIndex] ?: 0f
    val targetWidthDp = with(density) { (itemWidths[safeIndex] ?: 0).toDp() }

    val animatedOffsetPx by animateDpAsState(
        targetValue = with(density) { targetOffsetPx.toDp() },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "capsuleOffset",
    )
    val animatedWidthDp by animateDpAsState(
        targetValue = targetWidthDp,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "capsuleWidth",
    )

    val containerModifier = if (fillWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier.wrapContentWidth(Alignment.Start)
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = containerModifier,
    ) {
        Box(
            modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
                .height(height)
                .padding(3.dp),
        ) {
            if (animatedWidthDp > 0.dp) {
                Surface(
                    color = indicatorColor,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, indicatorBorderColor),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = with(density) { animatedOffsetPx.toPx() }.roundToInt(),
                                y = 0,
                            )
                        }
                        .width(animatedWidthDp)
                        .fillMaxHeight(),
                ) {}
            }

            Row(
                modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                labels.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val hovered by interactionSource.collectIsHoveredAsState()
                    val textColor by animateColorAsState(
                        targetValue = when {
                            selected -> selectedTextColor
                            hovered -> ArgonText
                            else -> ArgonMuted
                        },
                        animationSpec = tween(durationMillis = 140),
                        label = "capsuleTextColor",
                    )

                    val itemModifier = (if (fillWidth) Modifier.weight(1f) else Modifier.wrapContentWidth())
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            itemOffsets[idx] = coords.positionInParent().x
                            itemWidths[idx] = coords.size.width
                        }
                        .clip(RoundedCornerShape(7.dp))
                        .hoverable(interactionSource)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            if (!selected) onSelectIndex(idx)
                        }
                        .padding(horizontal = 12.dp)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = itemModifier,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
