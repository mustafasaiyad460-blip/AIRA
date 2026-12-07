package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ArushiDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimary,
    primaryContainer = NeonViolet,
    onPrimaryContainer = LavenderGlow,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF4A154B),
    onSecondaryContainer = RoseGlow,
    tertiary = EmeraldOnline,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianCardBorder,
    error = CrimsonError,
    onError = TextPrimary
)

private val ArushiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun ArushiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ArushiDarkColorScheme,
        typography = ArushiTypography,
        shapes = ArushiShapes,
        content = content
    )
}
