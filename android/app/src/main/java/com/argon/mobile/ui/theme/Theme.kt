package com.argon.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ArgonBackground = Color(0xFF000000)
val ArgonSurface = Color(0xFF0D0F14)
val ArgonSurfaceVariant = Color(0xFF161922)
val ArgonBorder = Color(0x14FFFFFF)
val ArgonBorderStrong = Color(0x26FFFFFF)
val ArgonAccent = Color(0xFF38BDF8)
val ArgonOnAccent = Color(0xFF001622)
val ArgonPrimary = Color(0xFFF5F5F7)
val ArgonOnPrimary = Color(0xFF090B10)
val ArgonTextPrimary = Color(0xFFF5F5F7)
val ArgonTextSecondary = Color(0xFF9CA3AF)
val ArgonTextMuted = Color(0xFF6B7280)
val ArgonSuccess = Color(0xFF30D158)
val ArgonWarning = Color(0xFFFF9F0A)
val ArgonError = Color(0xFFFF453A)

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
