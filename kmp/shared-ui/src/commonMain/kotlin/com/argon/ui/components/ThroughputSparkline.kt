package com.argon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonPrimary

/**
 * Lightweight monochrome throughput sparkline.
 * Renders a calm solid baseline when idle (`showBaseline = true`) and a soft
 * vertical gradient fill with crisp stroke while transferring.
 */
@Composable
fun ThroughputSparkline(
    history: List<Double>,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    height: Dp = 20.dp,
    showBaseline: Boolean = true,
    strokeColor: Color = ArgonPrimary,
    baselineColor: Color = ArgonBorderStrong,
    strokeWidth: Dp = 1.6.dp,
) {
    val sanitized = history.map { if (it.isFinite() && it > 0.0) it else 0.0 }
    val maxVal = sanitized.maxOrNull() ?: 0.0
    val isIdle = sanitized.size < 2 || maxVal <= 0.0
    if (isIdle && !showBaseline) return

    Canvas(modifier = modifier.size(width = width, height = height)) {
        val baseY = (size.height - 2.dp.toPx()).coerceAtLeast(1f)
        if (isIdle) {
            drawLine(
                color = baselineColor,
                start = Offset(0f, baseY),
                end = Offset(size.width, baseY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }

        val topPad = 2.dp.toPx()
        val usableHeight = (baseY - topPad).coerceAtLeast(1f)
        val stepX = size.width / (sanitized.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        sanitized.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / maxVal).toFloat().coerceIn(0f, 1f)
            val y = baseY - normalized * usableHeight
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                0f to strokeColor.copy(alpha = 0.28f),
                1f to Color.Transparent,
            ),
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
