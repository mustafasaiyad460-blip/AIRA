package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.data.AssistantPersona
import com.example.data.PersonaPalette

val LocalPersonaPalette = staticCompositionLocalOf { PersonaPalette.YhwachPalette }

private fun buildPersonaColorScheme(palette: PersonaPalette) = darkColorScheme(
    primary = palette.primaryAccent,
    onPrimary = palette.buttonContentOnAccent,
    primaryContainer = palette.dimAccent,
    onPrimaryContainer = palette.brightAccent,
    secondary = palette.secondaryAccent,
    onSecondary = palette.buttonContentOnAccent,
    secondaryContainer = palette.secondaryContainer,
    onSecondaryContainer = palette.brightAccent,
    tertiary = EmeraldOnline,
    onTertiary = palette.backgroundDeep,
    background = palette.backgroundDeep,
    onBackground = palette.textPrimary,
    surface = palette.surface,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.card,
    onSurfaceVariant = palette.textSecondary,
    outline = palette.cardBorder,
    error = CrimsonError,
    onError = palette.textPrimary
)

private val ArushiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun ArushiTheme(
    persona: AssistantPersona = AssistantPersona.YHWACH,
    content: @Composable () -> Unit
) {
    val palette = PersonaPalette.forPersona(persona)
    CompositionLocalProvider(LocalPersonaPalette provides palette) {
        MaterialTheme(
            colorScheme = buildPersonaColorScheme(palette),
            typography = ArushiTypography,
            shapes = ArushiShapes,
            content = content
        )
    }
}
