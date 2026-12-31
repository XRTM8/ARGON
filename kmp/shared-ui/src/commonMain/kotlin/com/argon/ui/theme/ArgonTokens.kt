package com.argon.ui.theme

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.argon.ui.resources.Res
import com.argon.ui.resources.ibm_plex_sans_arabic_bold
import com.argon.ui.resources.ibm_plex_sans_arabic_medium
import com.argon.ui.resources.ibm_plex_sans_arabic_regular
import com.argon.ui.resources.ibm_plex_sans_arabic_semibold
import org.jetbrains.compose.resources.Font

@Immutable
data class ArgonColors(
    val isDark: Boolean,
    val background: Color,
    val sidebar: Color,
    val panel: Color,
    val surface: Color,
    val surfaceHover: Color,
    val border: Color,
    val borderStrong: Color,
    val primary: Color,
    val onPrimary: Color,
    val text: Color,
    val muted: Color,
    val subtle: Color,
    val danger: Color,
)

val DarkArgonColors = ArgonColors(
    isDark = true,
    background = Color(0xFF050505),
    sidebar = Color(0xFF0B0B0B),
    panel = Color(0xFF131313),
    surface = Color(0xFF1B1B1B),
    surfaceHover = Color(0xFF222222),
    border = Color(0xFF242424),
    borderStrong = Color(0xFF333333),
    primary = Color(0xFFF2F2F0),
    onPrimary = Color(0xFF050505),
    text = Color(0xFFE8E8E6),
    muted = Color(0xFFA8A8A4),
    subtle = Color(0xFF8A8A86),
    danger = Color(0xFFF05B52),
)

val LightArgonColors = ArgonColors(
    isDark = false,
    background = Color(0xFFFAFAFB),
    sidebar = Color(0xFFF4F4F5),
    panel = Color(0xFFFFFFFF),
    surface = Color(0xFFEFEFF1),
    surfaceHover = Color(0xFFE6E6E9),
    border = Color(0xFFE2E2E6),
    borderStrong = Color(0xFFCCCCD2),
    primary = Color(0xFF141414),
    onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFF18181B),
    muted = Color(0xFF52525B),
    subtle = Color(0xFF71717A),
    danger = Color(0xFFDC2626),
)

val LocalArgonColors = staticCompositionLocalOf { DarkArgonColors }
val LocalArgonIsCompact = staticCompositionLocalOf { false }

val ArgonBackground: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.background
val ArgonSidebar: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.sidebar
val ArgonInput: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.sidebar
val ArgonPanel: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.panel
val ArgonSurface: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surface
val ArgonSurfaceHover: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surfaceHover
val ArgonBorder: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.border
val ArgonBorderStrong: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.borderStrong
val ArgonPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.primary
val ArgonOnPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.onPrimary
val ArgonText: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.text
val ArgonMuted: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.muted
val ArgonSubtle: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.subtle
val ArgonDanger: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.danger

// Compatibility aliases matching Android/screen token names (strictly monochrome)
val ArgonSurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.panel
val ArgonSurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.surface
val ArgonAccent: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.primary
val ArgonOnAccent: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.onPrimary
val ArgonAccentSoft: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.primary.copy(alpha = 0.10f)
val ArgonTelemetry: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.primary
val ArgonTextPrimary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.text
val ArgonTextSecondary: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.muted
val ArgonTextMuted: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.subtle
val ArgonError: Color @Composable @ReadOnlyComposable get() = LocalArgonColors.current.danger

val ArgonObsidianBorder: BorderStroke
    @Composable @ReadOnlyComposable get() = BorderStroke(width = 1.dp, color = LocalArgonColors.current.border)

val ArgonObsidianStrongBorder: BorderStroke
    @Composable @ReadOnlyComposable get() = BorderStroke(width = 1.dp, color = LocalArgonColors.current.borderStrong)

@Composable
fun rememberArgonFontFamily(): FontFamily = FontFamily(
    Font(Res.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(Res.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(Res.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(Res.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

@Composable
fun argonTypography(fontFamily: FontFamily, isCompact: Boolean): Typography {
    return if (isCompact) {
        Typography(
            displaySmall = TextStyle(fontFamily = fontFamily, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            headlineSmall = TextStyle(fontFamily = fontFamily, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            titleLarge = TextStyle(fontFamily = fontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
            titleMedium = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            titleSmall = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 15.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontFamily = fontFamily, fontSize = 12.5.sp, lineHeight = 19.sp, fontFeatureSettings = "tnum"),
            labelLarge = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            labelMedium = TextStyle(fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            labelSmall = TextStyle(fontFamily = fontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
        )
    } else {
        Typography(
            displaySmall = TextStyle(fontFamily = fontFamily, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            headlineSmall = TextStyle(fontFamily = fontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            titleLarge = TextStyle(fontFamily = fontFamily, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
            titleMedium = TextStyle(fontFamily = fontFamily, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            titleSmall = TextStyle(fontFamily = fontFamily, fontSize = 13.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 21.sp),
            bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 13.5.sp, lineHeight = 20.sp),
            bodySmall = TextStyle(fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = "tnum"),
            labelLarge = TextStyle(fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            labelMedium = TextStyle(fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            labelSmall = TextStyle(fontFamily = fontFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
fun ArgonTheme(
    isDark: Boolean = true,
    isCompact: Boolean = false,
    isArabic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (isDark) DarkArgonColors else LightArgonColors
    val fontFamily = rememberArgonFontFamily()
    val typography = argonTypography(fontFamily = fontFamily, isCompact = isCompact)
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val scheme = if (isDark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            primaryContainer = colors.surface,
            onPrimaryContainer = colors.primary,
            secondaryContainer = colors.surface,
            onSecondaryContainer = colors.text,
            tertiaryContainer = colors.panel,
            onTertiaryContainer = colors.text,
            background = colors.background,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.muted,
            outline = colors.border,
            outlineVariant = colors.borderStrong,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            primaryContainer = colors.surface,
            onPrimaryContainer = colors.primary,
            secondaryContainer = colors.surface,
            onSecondaryContainer = colors.text,
            tertiaryContainer = colors.panel,
            onTertiaryContainer = colors.text,
            background = colors.background,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.muted,
            outline = colors.border,
            outlineVariant = colors.borderStrong,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    }

    CompositionLocalProvider(
        LocalArgonColors provides colors,
        LocalArgonIsCompact provides isCompact,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            content = content,
        )
    }
}
