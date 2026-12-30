package com.argon.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.ui.theme.ArgonAccent
import com.argon.mobile.ui.theme.ArgonBorder
import com.argon.mobile.ui.theme.ArgonSurface
import com.argon.mobile.ui.theme.ArgonTextPrimary
import com.argon.mobile.ui.theme.ArgonTextSecondary

@Composable
fun SlidingCapsuleTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    containerColor: Color = ArgonSurface,
    indicatorColor: Color = ArgonAccent.copy(alpha = 0.14f),
    indicatorBorderColor: Color = ArgonAccent.copy(alpha = 0.30f),
    selectedTextColor: Color = ArgonTextPrimary,
) {
    if (labels.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)
    val view = LocalView.current
    val layoutDirection = LocalLayoutDirection.current
    val animatedIndex by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slidingCapsuleIndex"
    )

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(3.dp)
        ) {
            val tabWidth = maxWidth / labels.size
            val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
            val rtlSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f

            Box(
                modifier = Modifier
                    .width(tabWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * tabWidthPx * rtlSign
                    }
            ) {
                Surface(
                    color = indicatorColor,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, indicatorBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                ) {}
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                labels.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    val textColor by animateColorAsState(
                        targetValue = if (selected) selectedTextColor else ArgonTextSecondary,
                        label = "slidingCapsuleText"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(11.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                if (!selected) {
                                    view.performCrispTick()
                                    onSelectIndex(idx)
                                }
                            }
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
