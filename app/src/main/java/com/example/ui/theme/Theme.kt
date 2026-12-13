package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArushiColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimary,
    primaryContainer = NeonViolet,
    onPrimaryContainer = LavenderGlow,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = LavenderGlow,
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

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFF4C1D95)
}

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
        colorScheme = ArushiColorScheme,
        typography = ArushiTypography,
        shapes = ArushiShapes,
        content = content
    )
}
