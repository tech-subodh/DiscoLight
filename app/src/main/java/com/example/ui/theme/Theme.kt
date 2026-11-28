package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DiscoDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = AmoledBlack,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = AmoledBlack,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = NeonMagenta,
    tertiary = NeonViolet,
    onTertiary = TextPrimary,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    error = NeonRed,
    onError = TextPrimary
)

@Composable
fun DiscoLightsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DiscoDarkColorScheme,
        typography = Typography,
        content = content
    )
}
