package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.live.AssistantState
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.RoseGlow
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun ArushiAudioWaveform(
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (startNanos == 0L) startNanos = now
                phase = (now - startNanos) / 1_000_000_000f
            }
        }
    }

    val isAudioOut = assistantState == AssistantState.SPEAKING || speakerLevel > 0.02f
    val rawLevel = when {
        isAudioOut -> speakerLevel
        assistantState == AssistantState.LISTENING -> micLevel
        assistantState == AssistantState.CONNECTING -> 0.25f
        else -> 0.04f
    }
    val smoothLevel by animateFloatAsState(
        targetValue = rawLevel,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "waveform_level"
    )

    val primaryAccent = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        emotion == ArushiEmotion.ANGRY -> Color(0xFFFF4D6D)
        emotion == ArushiEmotion.SHY -> RoseGlow
        isAudioOut -> NeonMagenta
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> ElectricViolet
    }
    val secondaryAccent = if (isAudioOut) LavenderGlow else ElectricViolet

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val barCount = 29
        val spacing = size.width / (barCount * 1.65f)
        val barWidth = ((size.width - spacing * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val totalW = barCount * barWidth + (barCount - 1) * spacing
        val startX = (size.width - totalW) / 2f
        val centerY = size.height / 2f
        val centerIdx = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distFromCenter = abs(i - centerIdx) / centerIdx
            val envelope = (1f - distFromCenter * distFromCenter * 0.72f).coerceIn(0.18f, 1f)
            val wave1 = sin(phase * 7.2f + i * 0.55f)
            val wave2 = sin(phase * 11.4f - i * 0.35f)
            val harmonic = ((wave1 * 0.6f + wave2 * 0.4f) + 1f) * 0.5f

            val minHeight = size.height * 0.14f
            val activeBoost = if (isAudioOut || assistantState == AssistantState.LISTENING) {
                (0.22f + smoothLevel * 0.85f) * (0.35f + harmonic * 0.65f)
            } else {
                0.18f + 0.12f * harmonic
            }

            val barH = (size.height * activeBoost * envelope).coerceIn(minHeight, size.height * 0.94f)
            val x = startX + i * (barWidth + spacing)
            val y = centerY - barH / 2f
            val alpha = (0.38f + 0.58f * envelope * (if (isAudioOut || assistantState == AssistantState.LISTENING) 1f else 0.6f))
                .coerceIn(0.2f, 0.96f)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = alpha),
                        secondaryAccent.copy(alpha = alpha * 0.85f)
                    ),
                    startY = y,
                    endY = y + barH
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
