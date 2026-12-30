package com.argon.mobile.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class ArgonColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val telemetry: Color,
    val primary: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
)

private val DarkArgonColors = ArgonColors(
    isDark = true,
    background = Color(0xFF090B10),
    surface = Color(0xFF10141E),
    surfaceVariant = Color(0xFF171D29),
    surfaceElevated = Color(0xFF1F2737),
    border = Color(0x16FFFFFF),
    borderStrong = Color(0x28FFFFFF),
    accent = Color(0xFF5C9DFF),
    onAccent = Color(0xFF060A12),
    accentSoft = Color(0x1F5C9DFF),
    telemetry = Color(0xFF10B981),
    primary = Color(0xFFF3F4F6),
    onPrimary = Color(0xFF060A12),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFFA3ABB8),
    textMuted = Color(0xFF7D8596),
    success = Color(0xFF10B981),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFEF4444),
)

private val LightArgonColors = ArgonColors(
    isDark = false,
    background = Color(0xFFF6F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECEFF3),
    surfaceElevated = Color(0xFFE1E5EC),
    border = Color(0x1A0F172A),
    borderStrong = Color(0x300F172A),
    accent = Color(0xFF2563EB),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x182563EB),
    telemetry = Color(0xFF059669),
    primary = Color(0xFF111827),
    onPrimary = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textMuted = Color(0xFF5B6472),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
)

val LocalArgonColors = staticCompositionLocalOf { DarkArgonColors }

val ArgonBackground: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.background
val ArgonSurface: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surface
val ArgonSurfaceTop: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surface
val ArgonSurfaceBottom: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surface
val ArgonSurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surfaceVariant
val ArgonSurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surfaceElevated
val ArgonBorder: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.border
val ArgonBorderTop: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.border
val ArgonBorderStrong: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.borderStrong
val ArgonAccent: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.accent
val ArgonOnAccent: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.onAccent
val ArgonAccentSoft: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.accentSoft
val ArgonTelemetry: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.telemetry
val ArgonPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.primary
val ArgonOnPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.onPrimary
val ArgonTextPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.textPrimary
val ArgonTextSecondary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.textSecondary
val ArgonTextMuted: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.textMuted
val ArgonSuccess: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.success
val ArgonWarning: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.warning
val ArgonError: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.error

val ArgonObsidianCardBrush: Brush
    @Composable @ReadOnlyComposable get() = SolidColor(LocalArgonColors.current.surface)

val ArgonObsidianBorder: BorderStroke
    @Composable @ReadOnlyComposable get() = BorderStroke(width = 1.dp, color = LocalArgonColors.current.border)

@Composable
@ReadOnlyComposable
fun argonTintedCardBrush(tint: Color, topAlpha: Float = 0.08f): Brush {
    val surface = LocalArgonColors.current.surface
    return SolidColor(
        Color(
            red = surface.red * (1f - topAlpha) + tint.red * topAlpha,
            green = surface.green * (1f - topAlpha) + tint.green * topAlpha,
            blue = surface.blue * (1f - topAlpha) + tint.blue * topAlpha,
            alpha = 1f
        )
    )
}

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
    val colors = if (isDark) DarkArgonColors else LightArgonColors
    val scheme = if (isDark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            primaryContainer = colors.surfaceVariant,
            onPrimaryContainer = colors.primary,
            secondaryContainer = colors.surfaceVariant,
            onSecondaryContainer = colors.primary,
            tertiaryContainer = colors.surfaceVariant,
            onTertiaryContainer = colors.primary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.error
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            primaryContainer = colors.surfaceVariant,
            onPrimaryContainer = colors.primary,
            secondaryContainer = colors.surfaceVariant,
            onSecondaryContainer = colors.primary,
            tertiaryContainer = colors.surfaceVariant,
            onTertiaryContainer = colors.primary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.error
        )
    }
    CompositionLocalProvider(LocalArgonColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ArgonTypography,
            content = content
        )
    }
}
