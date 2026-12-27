package com.argon.mobile.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

var isArgonDarkTheme by mutableStateOf(true)

val ArgonBackground: Color get() = if (isArgonDarkTheme) Color(0xFF090B10) else Color(0xFFFAFAFB)
val ArgonSurface: Color get() = if (isArgonDarkTheme) Color(0xFF10141E) else Color(0xFFFFFFFF)
val ArgonSurfaceTop: Color get() = ArgonSurface
val ArgonSurfaceBottom: Color get() = ArgonSurface
val ArgonSurfaceVariant: Color get() = if (isArgonDarkTheme) Color(0xFF171D29) else Color(0xFFF1F3F6)
val ArgonSurfaceElevated: Color get() = if (isArgonDarkTheme) Color(0xFF1E2534) else Color(0xFFE6E9EF)
val ArgonBorder: Color get() = if (isArgonDarkTheme) Color(0x11FFFFFF) else Color(0x170F1014)
val ArgonBorderTop: Color get() = ArgonBorder
val ArgonBorderStrong: Color get() = if (isArgonDarkTheme) Color(0x21FFFFFF) else Color(0x2E0F1014)
val ArgonAccent: Color get() = if (isArgonDarkTheme) Color(0xFF5C9DFF) else Color(0xFF2563EB)
val ArgonOnAccent: Color get() = if (isArgonDarkTheme) Color(0xFF060A12) else Color(0xFFFFFFFF)
val ArgonAccentSoft: Color get() = if (isArgonDarkTheme) Color(0x1E5C9DFF) else Color(0x1A2563EB)
val ArgonTelemetry: Color get() = if (isArgonDarkTheme) Color(0xFF10B981) else Color(0xFF059669)
val ArgonPrimary: Color get() = if (isArgonDarkTheme) Color(0xFFF3F4F6) else Color(0xFF111318)
val ArgonOnPrimary: Color get() = if (isArgonDarkTheme) Color(0xFF060A12) else Color(0xFFFFFFFF)
val ArgonTextPrimary: Color get() = if (isArgonDarkTheme) Color(0xFFF3F4F6) else Color(0xFF111318)
val ArgonTextSecondary: Color get() = if (isArgonDarkTheme) Color(0xFF9CA3AF) else Color(0xFF5A606E)
val ArgonTextMuted: Color get() = Color(0xFF6B7280)
val ArgonSuccess: Color get() = if (isArgonDarkTheme) Color(0xFF10B981) else Color(0xFF059669)
val ArgonWarning: Color get() = if (isArgonDarkTheme) Color(0xFFF59E0B) else Color(0xFFD97706)
val ArgonError: Color get() = if (isArgonDarkTheme) Color(0xFFEF4444) else Color(0xFFDC2626)

val ArgonObsidianCardBrush: Brush
    get() = SolidColor(ArgonSurface)

val ArgonObsidianBorder: BorderStroke
    get() = BorderStroke(width = 1.dp, color = ArgonBorder)

fun argonTintedCardBrush(tint: Color, topAlpha: Float = 0.08f): Brush =
    SolidColor(
        Color(
            red = ArgonSurface.red * (1f - topAlpha) + tint.red * topAlpha,
            green = ArgonSurface.green * (1f - topAlpha) + tint.green * topAlpha,
            blue = ArgonSurface.blue * (1f - topAlpha) + tint.blue * topAlpha,
            alpha = 1f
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

@Composable
fun ArgonTheme(isDark: Boolean = true, content: @Composable () -> Unit) {
    isArgonDarkTheme = isDark
    val scheme = if (isDark) {
        darkColorScheme(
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
    } else {
        lightColorScheme(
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
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = ArgonTypography,
        content = content
    )
}
