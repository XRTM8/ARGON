package com.argon.mobile.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ArgonBackground = Color(0xFF090A0E)
val ArgonSurface = Color(0xFF13161E)
val ArgonSurfaceTop = Color(0xFF191D27)
val ArgonSurfaceBottom = Color(0xFF10131A)
val ArgonSurfaceVariant = Color(0xFF191D27)
val ArgonSurfaceElevated = Color(0xFF212634)
val ArgonBorder = Color(0x14FFFFFF)
val ArgonBorderTop = Color(0x24FFFFFF)
val ArgonBorderStrong = Color(0x26FFFFFF)
val ArgonAccent = Color(0xFFE35B82)
val ArgonOnAccent = Color(0xFF210811)
val ArgonAccentSoft = Color(0x1EE35B82)
val ArgonTelemetry = Color(0xFF10B981)
val ArgonPrimary = Color(0xFFF3F4F6)
val ArgonOnPrimary = Color(0xFF060A12)
val ArgonTextPrimary = Color(0xFFF3F4F6)
val ArgonTextSecondary = Color(0xFF9CA3AF)
val ArgonTextMuted = Color(0xFF6B7280)
val ArgonSuccess = Color(0xFF10B981)
val ArgonWarning = Color(0xFFF59E0B)
val ArgonError = Color(0xFFEF4444)

val ArgonObsidianCardBrush: Brush
    get() = Brush.verticalGradient(
        colors = listOf(ArgonSurfaceTop, ArgonSurfaceBottom)
    )

val ArgonObsidianBorder: BorderStroke
    get() = BorderStroke(
        width = 1.dp,
        brush = Brush.verticalGradient(
            colors = listOf(ArgonBorderTop, ArgonBorder)
        )
    )

fun argonTintedCardBrush(tint: Color, topAlpha: Float = 0.09f): Brush =
    Brush.verticalGradient(
        colors = listOf(
            Color(
                red = ArgonSurfaceTop.red * (1f - topAlpha) + tint.red * topAlpha,
                green = ArgonSurfaceTop.green * (1f - topAlpha) + tint.green * topAlpha,
                blue = ArgonSurfaceTop.blue * (1f - topAlpha) + tint.blue * topAlpha,
                alpha = 1f
            ),
            ArgonSurfaceBottom
        )
    )

private val ArgonTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum"),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
)

private val ArgonColorScheme = darkColorScheme(
    primary = ArgonPrimary,
    onPrimary = ArgonOnPrimary,
    secondary = ArgonPrimary,
    onSecondary = ArgonOnPrimary,
    primaryContainer = ArgonSurfaceVariant,
    onPrimaryContainer = ArgonPrimary,
    secondaryContainer = ArgonSurfaceVariant,
    onSecondaryContainer = ArgonPrimary,
    tertiaryContainer = ArgonSurfaceVariant,
    onTertiaryContainer = ArgonPrimary,
    background = ArgonBackground,
    onBackground = ArgonTextPrimary,
    surface = ArgonSurface,
    onSurface = ArgonTextPrimary,
    surfaceVariant = ArgonSurfaceVariant,
    onSurfaceVariant = ArgonTextSecondary,
    outline = ArgonBorder,
    error = ArgonError
)

@Composable
fun ArgonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArgonColorScheme,
        typography = ArgonTypography,
        content = content
    )
}
