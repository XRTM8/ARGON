package com.argon.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ArgonBackground = Color(0xFF000000)
val ArgonSurface = Color(0xFF0A0A0A)
val ArgonSurfaceVariant = Color(0xFF161616)
val ArgonBorder = Color(0xFF222222)
val ArgonPrimary = Color(0xFFFFFFFF)
val ArgonOnPrimary = Color(0xFF000000)
val ArgonTextPrimary = Color(0xFFF5F5F5)
val ArgonTextSecondary = Color(0xFF8E8E93)
val ArgonSuccess = Color(0xFF30D158)
val ArgonError = Color(0xFFFF453A)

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
        content = content
    )
}
