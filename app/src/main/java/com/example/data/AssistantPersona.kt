package com.example.data

import androidx.compose.ui.graphics.Color

enum class AssistantPersona(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val geminiVoiceName: String,
    val traits: List<String>
) {
    ARUSHI(
        id = "arushi",
        displayName = "Arushi",
        subtitle = "Your Smart Companion",
        geminiVoiceName = "Leda",
        traits = listOf(
            "Warm & Playful",
            "Expressive & Caring",
            "Smart Action Helper",
            "Always Remembering"
        )
    ),
    YHWACH(
        id = "yhwach",
        displayName = "Yhwach",
        subtitle = "The Almighty AI Assistant",
        geminiVoiceName = "Charon",
        traits = listOf(
            "Cold & Calculative",
            "All Knowing",
            "Dominant Support",
            "Always with you"
        )
    );

    companion object {
        fun fromId(raw: String?): AssistantPersona {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: YHWACH
        }
    }
}

data class PersonaPalette(
    val backgroundDeep: Color,
    val surface: Color,
    val card: Color,
    val cardBorder: Color,
    val primaryAccent: Color,
    val brightAccent: Color,
    val dimAccent: Color,
    val secondaryAccent: Color,
    val secondaryContainer: Color,
    val buttonContentOnAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
) {
    companion object {
        val ArushiPalette = PersonaPalette(
            backgroundDeep = Color(0xFF090612),
            surface = Color(0xFF130E24),
            card = Color(0xFF1C1535),
            cardBorder = Color(0xFF3B2D66),
            primaryAccent = Color(0xFF7C3AED),
            brightAccent = Color(0xFFC4B5FD),
            dimAccent = Color(0xFF5B21B6),
            secondaryAccent = Color(0xFFEC4899),
            secondaryContainer = Color(0xFF4C1D95),
            buttonContentOnAccent = Color(0xFFF8FAFC),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF94A3B8)
        )

        val YhwachPalette = PersonaPalette(
            backgroundDeep = Color(0xFF060508),
            surface = Color(0xFF0D0A10),
            card = Color(0xFF130F16),
            cardBorder = Color(0xFF5C441B),
            primaryAccent = Color(0xFFF2BC4B),
            brightAccent = Color(0xFFFFE599),
            dimAccent = Color(0xFF9C7225),
            secondaryAccent = Color(0xFFE5A435),
            secondaryContainer = Color(0xFF6B0F1A),
            buttonContentOnAccent = Color(0xFF060508),
            textPrimary = Color(0xFFFAF4E6),
            textSecondary = Color(0xFFCBBBA0),
            textMuted = Color(0xFF8C7B60)
        )

        fun forPersona(persona: AssistantPersona): PersonaPalette = when (persona) {
            AssistantPersona.ARUSHI -> ArushiPalette
            AssistantPersona.YHWACH -> YhwachPalette
        }
    }
}
