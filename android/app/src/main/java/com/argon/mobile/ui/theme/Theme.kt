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
val ArgonSurface = Color(0xFF101115)
val ArgonSurfaceVariant = Color(0xFF1B1D24)
val ArgonBorder = Color(0xFF2B2E38)
val ArgonPrimary = Color(0xFFFFFFFF)
val ArgonOnPrimary = Color(0xFF000000)
val ArgonTextPrimary = Color(0xFFF5F5F7)
val ArgonTextSecondary = Color(0xFFA1A1AA)
val ArgonSuccess = Color(0xFF30D158)
val ArgonWarning = Color(0xFFFF9F0A)
val ArgonError = Color(0xFFFF453A)

private val ArgonTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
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
