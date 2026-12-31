package com.argon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface

/**
 * Monochrome keyboard shortcut keycap (`Ctrl+K`, `Ctrl+N`, `Esc`, `↑↓`, `Enter`).
 */
@Composable
fun ArgonKeycap(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = ArgonSurface,
    contentColor: Color = ArgonSubtle,
    borderColor: Color = ArgonBorder,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        ArgonLtrText(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.2.sp,
            ),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
