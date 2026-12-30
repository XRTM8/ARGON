package com.argon.mobile.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.argon.mobile.ui.theme.ArgonSurfaceElevated
import com.argon.mobile.ui.theme.ArgonSurfaceVariant

/**
 * Single synchronized shimmer brush shared across skeleton placeholders.
 */
@Composable
fun rememberArgonShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "argonShimmer")
    val translate by transition.animateFloat(
        initialValue = -320f,
        targetValue = 960f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "argonShimmerOffset"
    )
    val base = ArgonSurfaceVariant
    val highlight = ArgonSurfaceElevated
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate, 0f),
        end = Offset(translate + 320f, 120f)
    )
}

@Composable
fun ArgonShimmerBlock(
    modifier: Modifier = Modifier,
    brush: Brush = rememberArgonShimmerBrush(),
    shape: Shape = RoundedCornerShape(8.dp),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun MediaProbeSkeletonRow(modifier: Modifier = Modifier) {
    val brush = rememberArgonShimmerBrush()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ArgonShimmerBlock(
            brush = brush,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(width = 64.dp, height = 40.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArgonShimmerBlock(
                brush = brush,
                modifier = Modifier.fillMaxWidth(0.78f).height(11.dp)
            )
            ArgonShimmerBlock(
                brush = brush,
                modifier = Modifier.width(120.dp).height(9.dp)
            )
        }
    }
}
