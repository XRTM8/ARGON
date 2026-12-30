package com.argon.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.argon.mobile.ui.theme.ArgonTextPrimary

/**
 * Unified Monochrome Ring + A-Frame + Transfer Arrow emblem for ARGON
 * matching ic_launcher_foreground.xml and desktop ArgonMark.
 */
@Composable
fun ArgonMark(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val primaryColor = ArgonTextPrimary
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 108f
        val sy = this.size.height / 108f

        drawCircle(
            color = primaryColor.copy(alpha = 0.22f),
            radius = 36f * sx,
            center = Offset(54f * sx, 54f * sy),
            style = Stroke(width = 3.2f * sx)
        )

        val aFrame = Path().apply {
            moveTo(54f * sx, 27f * sy)
            lineTo(77f * sx, 77f * sy)
            lineTo(66.5f * sx, 77f * sy)
            lineTo(54f * sx, 48.5f * sy)
            lineTo(41.5f * sx, 77f * sy)
            lineTo(31f * sx, 77f * sy)
            close()
        }
        drawPath(path = aFrame, color = primaryColor)

        val arrow = Path().apply {
            moveTo(51.5f * sx, 55f * sy)
            lineTo(56.5f * sx, 55f * sy)
            lineTo(56.5f * sx, 68f * sy)
            lineTo(62f * sx, 68f * sy)
            lineTo(54f * sx, 78f * sy)
            lineTo(46f * sx, 68f * sy)
            lineTo(51.5f * sx, 68f * sy)
            close()
        }
        drawPath(path = arrow, color = primaryColor.copy(alpha = 0.82f))
    }
}
