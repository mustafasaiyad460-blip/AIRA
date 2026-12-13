package com.example.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantPersona
import com.example.live.AssistantState
import com.example.ui.theme.AlmightyCrimson
import com.example.ui.theme.AlmightyGold
import com.example.ui.theme.AlmightyGoldBright
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalPersonaPalette
import com.example.ui.theme.ObsidianDeep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

enum class ArushiEmotion(val label: String) {
    NORMAL("Natural"),
    HAPPY("Playful"),
    SHY("Shy & Blushing"),
    ANGRY("Annoyed / Angry"),
    TEASING("Teasing")
}

private enum class ArushiPortraitAsset {
    NORMAL,
    SHY,
    ANGRY
}

private const val ARUSHI_FACE_SHADER_SRC = """
    uniform shader content;
    uniform float2 iResolution;
    uniform float uMouthOpen;
    uniform float uLipRound;
    uniform float uBlink;
    uniform float uBlush;
    uniform float uAngry;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);

        float2 mouthCenter = float2(0.440, 0.427);
        float theta = -0.27;
        float c = cos(theta);
        float s = sin(theta);

        float2 rel = uv - mouthCenter;
        rel.x *= aspect;
        float2 mLocal = float2(rel.x * c + rel.y * s, -rel.x * s + rel.y * c);

        float2 sampleUv = uv;
        float cavityShadow = 0.0;
        float teethHighlight = 0.0;

        float rx = 0.056 - (uLipRound * 0.012);
        float ry = 0.044 + (uMouthOpen * 0.020);
        float2 normM = float2(mLocal.x / rx, mLocal.y / ry);
        float distM2 = dot(normM, normM);

        if (distM2 < 1.0 && uMouthOpen > 0.005) {
            float falloff = smoothstep(1.0, 0.05, sqrt(distM2));
            float horizCurve = smoothstep(1.0, 0.0, abs(mLocal.x) / 0.048);

            float lowerDrop = uMouthOpen * 0.019 * falloff * horizCurve;
            float upperLift = uMouthOpen * 0.006 * falloff * horizCurve;

            float dyDisp = 0.0;
            if (mLocal.y >= 0.0) {
                dyDisp = -lowerDrop * smoothstep(0.0, 0.012, mLocal.y + 0.003);
            } else {
                dyDisp = upperLift * smoothstep(0.0, 0.010, -mLocal.y + 0.002);
            }

            float dxDisp = -mLocal.x * (uLipRound * 0.10 * falloff * uMouthOpen);
            float2 worldDisp = float2(dxDisp * c - dyDisp * s, dxDisp * s + dyDisp * c);
            worldDisp.x /= aspect;
            sampleUv += worldDisp;

            float halfGap = uMouthOpen * 0.0115 * horizCurve;
            float absY = abs(mLocal.y - uMouthOpen * 0.002);
            if (halfGap > 0.0012 && abs(mLocal.x) < 0.036) {
                float gapEdge = smoothstep(halfGap, halfGap * 0.25, absY);
                float cornerFade = smoothstep(0.036, 0.016, abs(mLocal.x));
                cavityShadow = gapEdge * cornerFade * smoothstep(0.03, 0.22, uMouthOpen);

                float teethBand = smoothstep(0.004, 0.0, abs(mLocal.y + halfGap * 0.35));
                teethHighlight = teethBand * cornerFade * smoothstep(0.32, 0.78, uMouthOpen) * 0.32;
            }
        }

        float2 leftEye = float2(0.344, 0.328);
        float2 rightEye = float2(0.465, 0.294);
        float eyeLidMix = 0.0;

        if (uBlink > 0.01) {
            for (int i = 0; i < 2; i++) {
                float2 eCenter = (i == 0) ? leftEye : rightEye;
                float2 eRel = uv - eCenter;
                eRel.x *= aspect;
                float2 eLoc = float2(eRel.x * c + eRel.y * s, -eRel.x * s + eRel.y * c);
                float2 eNorm = float2(eLoc.x / 0.032, eLoc.y / (0.018 * (1.0 - 0.3 * uBlink)));
                float eDist = dot(eNorm, eNorm);
                if (eDist < 1.0) {
                    float eFall = smoothstep(1.0, 0.2, sqrt(eDist));
                    if (eLoc.y < 0.006) {
                        float lidPull = -uBlink * 0.014 * eFall;
                        float2 lidWorld = float2(-lidPull * s / aspect, lidPull * c);
                        sampleUv += lidWorld;
                    }
                    eyeLidMix = max(eyeLidMix, eFall * uBlink * 0.65);
                }
            }
        }

        half4 baseColor = content.eval(sampleUv * iResolution);

        if (cavityShadow > 0.001) {
            half3 mouthDark = half3(0.11, 0.03, 0.05);
            half3 teethCol = half3(0.84, 0.78, 0.79);
            half3 interior = mix(mouthDark, teethCol, half(teethHighlight));
            baseColor.rgb = mix(baseColor.rgb, interior, half(cavityShadow * 0.90));
        }

        if (eyeLidMix > 0.01) {
            half3 lidTone = half3(0.68, 0.50, 0.50);
            baseColor.rgb = mix(baseColor.rgb, lidTone, half(eyeLidMix * 0.55));
        }

        if (uBlush > 0.01) {
            float2 lCheek = float2(0.325, 0.390);
            float2 rCheek = float2(0.505, 0.348);
            float dL = length((uv - lCheek) * float2(aspect, 1.0));
            float dR = length((uv - rCheek) * float2(aspect, 1.0));
            float blushField = smoothstep(0.085, 0.01, dL) + smoothstep(0.085, 0.01, dR);
            blushField = clamp(blushField, 0.0, 1.0);
            half3 roseTint = half3(0.95, 0.42, 0.52);
            baseColor.rgb = mix(baseColor.rgb, max(baseColor.rgb, roseTint) * half3(1.0, 0.86, 0.88), half(blushField * uBlush * 0.28));
        }

        if (uAngry > 0.01) {
            float edgeDist = length(uv - float2(0.45, 0.38));
            float rim = smoothstep(0.25, 0.72, edgeDist);
            baseColor.rgb = mix(baseColor.rgb, baseColor.rgb * half3(1.08, 0.88, 0.96) + half3(0.05, 0.0, 0.02), half(rim * uAngry * 0.55));
        }

        return baseColor;
    }
"""

@Composable
fun ArushiLivePortrait(
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    modifier: Modifier = Modifier,
    persona: AssistantPersona = AssistantPersona.YHWACH,
    edgeVignette: Boolean = true
) {
    val palette = LocalPersonaPalette.current
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                timeSec = (frameNanos - startNanos) / 1_000_000_000f
            }
        }
    }

    val isAudioSpeaking = assistantState == AssistantState.SPEAKING || speakerLevel > 0.02f

    val smoothSpeechRms by animateFloatAsState(
        targetValue = if (isAudioSpeaking) speakerLevel else 0f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "portrait_speech_rms"
    )
    val smoothMicRms by animateFloatAsState(
        targetValue = if (assistantState == AssistantState.LISTENING) micLevel else 0f,
        animationSpec = spring(stiffness = 440f, dampingRatio = 0.8f),
        label = "portrait_mic_rms"
    )

    val activeLevel = when {
        isAudioSpeaking -> smoothSpeechRms
        assistantState == AssistantState.LISTENING -> smoothMicRms
        else -> 0f
    }

    val breathSin = sin(timeSec * 1.4f)
    val swaySin = sin(timeSec * 0.65f)

    if (persona == AssistantPersona.ARUSHI) {
        val targetAsset = when (emotion) {
            ArushiEmotion.ANGRY -> ArushiPortraitAsset.ANGRY
            ArushiEmotion.SHY -> ArushiPortraitAsset.SHY
            else -> ArushiPortraitAsset.NORMAL
        }

        val syllableWave = (0.64f + 0.24f * sin(timeSec * 16.5f) + 0.12f * sin(timeSec * 27.3f)).coerceIn(0.25f, 1.0f)
        val mouthOpen = if (isAudioSpeaking && smoothSpeechRms > 0.025f) {
            (smoothSpeechRms * 1.18f * syllableWave).coerceIn(0f, 1f)
        } else {
            0f
        }
        val lipRound = ((sin(timeSec * 9.2f) + 1f) * 0.5f) * if (mouthOpen > 0.05f) 0.8f else 0f

        val blinkPhase = timeSec % 3.8f
        val blinkAmount = if (blinkPhase in 3.55f..3.74f) {
            val norm = (blinkPhase - 3.55f) / 0.19f
            sin(norm * PI).toFloat().pow(1.4f)
        } else {
            0f
        }

        val blushAmount by animateFloatAsState(
            targetValue = if (emotion == ArushiEmotion.SHY) 1f else 0f,
            animationSpec = tween(550),
            label = "arushi_blush"
        )
        val angryAmount by animateFloatAsState(
            targetValue = if (emotion == ArushiEmotion.ANGRY) 1f else 0f,
            animationSpec = tween(420),
            label = "arushi_angry"
        )

        val nodOffset = if (mouthOpen > 0.05f) sin(timeSec * 6.8f) * mouthOpen * 2.6f else 0f
        val angryShake = if (emotion == ArushiEmotion.ANGRY && mouthOpen > 0.1f) {
            sin(timeSec * 24f) * mouthOpen * 1.4f
        } else {
            0f
        }
        val presenceScale by animateFloatAsState(
            targetValue = when {
                isAudioSpeaking -> 1.04f
                assistantState == AssistantState.LISTENING -> 1.025f
                else -> 1.0f
            },
            animationSpec = tween(600, easing = FastOutSlowInEasing),
            label = "arushi_presence_scale"
        )
        val tiltTarget = when (emotion) {
            ArushiEmotion.SHY -> -2.2f
            ArushiEmotion.ANGRY -> 1.6f
            ArushiEmotion.TEASING -> -1.4f
            else -> 0f
        }
        val emotionTilt by animateFloatAsState(
            targetValue = tiltTarget,
            animationSpec = tween(550),
            label = "arushi_tilt"
        )

        val auraColor by animateColorAsState(
            targetValue = when {
                assistantState == AssistantState.ERROR -> CrimsonError
                emotion == ArushiEmotion.ANGRY -> Color(0xFFFF3B5C)
                emotion == ArushiEmotion.SHY -> Color(0xFFF43F5E)
                assistantState == AssistantState.SPEAKING -> palette.secondaryAccent
                assistantState == AssistantState.LISTENING -> EmeraldOnline
                assistantState == AssistantState.CONNECTING -> AmberConnecting
                else -> palette.primaryAccent
            },
            animationSpec = tween(420),
            label = "arushi_aura_color"
        )

        val runtimeShader = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { RuntimeShader(ARUSHI_FACE_SHADER_SRC) }.getOrNull()
            } else {
                null
            }
        }

        Box(
            modifier = modifier.background(palette.backgroundDeep),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val liveScale = presenceScale + breathSin * 0.008f + mouthOpen * 0.010f
                        scaleX = liveScale
                        scaleY = liveScale
                        translationY = (breathSin * 3.2f + nodOffset)
                        translationX = (swaySin * 2.2f + angryShake)
                        rotationZ = emotionTilt + swaySin * 0.75f
                        rotationY = swaySin * 1.4f + (if (emotion == ArushiEmotion.SHY) 2.2f else 0f)
                        rotationX = breathSin * 0.8f
                        cameraDistance = 14f * density

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null) {
                            renderEffect = buildArushiRenderEffect(
                                shader = runtimeShader,
                                width = size.width,
                                height = size.height,
                                mouthOpen = mouthOpen,
                                lipRound = lipRound,
                                blink = blinkAmount,
                                blush = blushAmount,
                                angry = angryAmount
                            )
                        }
                    }
            ) {
                Crossfade(
                    targetState = targetAsset,
                    animationSpec = tween(420),
                    label = "arushi_expression_crossfade"
                ) { asset ->
                    val drawableRes = when (asset) {
                        ArushiPortraitAsset.NORMAL -> R.drawable.arushi_normal
                        ArushiPortraitAsset.SHY -> R.drawable.arushi_shy
                        ArushiPortraitAsset.ANGRY -> R.drawable.arushi_angry
                    }
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = "Arushi Smart Companion portrait",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || runtimeShader == null) {
                    FallbackFacialArticulationOverlay(
                        mouthOpen = mouthOpen,
                        blinkAmount = blinkAmount,
                        blushAmount = blushAmount
                    )
                }
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val auraStrength = (0.12f + activeLevel * 0.28f).coerceIn(0.08f, 0.42f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, auraColor.copy(alpha = auraStrength)),
                        center = Offset(size.width * 0.46f, size.height * 0.36f),
                        radius = size.maxDimension * 0.65f
                    )
                )
                if (edgeVignette) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to palette.backgroundDeep,
                            0.12f to Color.Transparent,
                            0.88f to Color.Transparent,
                            1.0f to palette.backgroundDeep
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to palette.backgroundDeep.copy(alpha = 0.25f),
                            0.15f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to palette.backgroundDeep
                        )
                    )
                }
            }
        }
    } else {
        // Yhwach — The Almighty AI Assistant living presence
        val speechCadence = if (isAudioSpeaking && smoothSpeechRms > 0.02f) {
            sin(timeSec * 11.5f) * smoothSpeechRms * 2.2f
        } else {
            0f
        }
        val presenceScale by animateFloatAsState(
            targetValue = when {
                isAudioSpeaking -> 1.032f
                assistantState == AssistantState.LISTENING -> 1.018f
                else -> 1.0f
            },
            animationSpec = tween(650, easing = FastOutSlowInEasing),
            label = "yhwach_presence_scale"
        )
        val auraColor by animateColorAsState(
            targetValue = when {
                assistantState == AssistantState.ERROR -> CrimsonError
                emotion == ArushiEmotion.ANGRY -> AlmightyCrimson
                assistantState == AssistantState.SPEAKING -> AlmightyGoldBright
                assistantState == AssistantState.LISTENING -> EmeraldOnline
                assistantState == AssistantState.CONNECTING -> AmberConnecting
                else -> AlmightyGold
            },
            animationSpec = tween(450),
            label = "yhwach_aura_color"
        )

        Box(
            modifier = modifier.background(palette.backgroundDeep),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.yhwach_portrait),
                contentDescription = "Yhwach The Almighty AI Assistant portrait",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val liveScale = presenceScale + breathSin * 0.006f + activeLevel * 0.012f
                        scaleX = liveScale
                        scaleY = liveScale
                        translationY = breathSin * 3.0f + speechCadence
                        translationX = swaySin * 2.0f
                        rotationY = swaySin * 1.1f
                        rotationX = breathSin * 0.6f
                        cameraDistance = 16f * density
                    }
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val auraStrength = (0.12f + activeLevel * 0.34f + (breathSin + 1f) * 0.03f).coerceIn(0.08f, 0.52f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = auraStrength * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.24f),
                        radius = size.maxDimension * 0.62f
                    )
                )
                if (edgeVignette) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to palette.backgroundDeep,
                            0.14f to Color.Transparent,
                            0.86f to Color.Transparent,
                            1.0f to palette.backgroundDeep
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to palette.backgroundDeep.copy(alpha = 0.32f),
                            0.16f to Color.Transparent,
                            0.68f to Color.Transparent,
                            1.0f to palette.backgroundDeep
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun PersonaEmblem(
    persona: AssistantPersona,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    if (persona == AssistantPersona.YHWACH) {
        QuincyAlmightyCrest(
            modifier = modifier,
            glowColor = AlmightyGoldBright,
            coreColor = AlmightyGold
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(palette.primaryAccent, palette.secondaryAccent)
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Arushi emblem",
                tint = Color.White,
                modifier = Modifier.fillMaxSize(0.56f)
            )
        }
    }
}

@Composable
fun QuincyAlmightyCrest(
    modifier: Modifier = Modifier,
    glowColor: Color = AlmightyGoldBright,
    coreColor: Color = AlmightyGold
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.46f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.34f),
                    coreColor.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.18f
            ),
            center = Offset(cx, cy),
            radius = r * 1.18f
        )

        val crossPath = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.14f, cy - r * 0.18f)
            lineTo(cx + r * 0.92f, cy)
            lineTo(cx + r * 0.14f, cy + r * 0.18f)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.14f, cy + r * 0.18f)
            lineTo(cx - r * 0.92f, cy)
            lineTo(cx - r * 0.14f, cy - r * 0.18f)
            close()
        }
        drawPath(
            path = crossPath,
            brush = Brush.radialGradient(
                colors = listOf(glowColor, coreColor),
                center = Offset(cx, cy),
                radius = r
            )
        )

        for (i in 0 until 8) {
            val angleDeg = 22.5f + i * 45f
            val rad = angleDeg * (PI / 180.0)
            val inner = r * 0.38f
            val outer = r * 0.66f
            drawLine(
                color = glowColor.copy(alpha = 0.78f),
                start = Offset(cx + cos(rad).toFloat() * inner, cy + sin(rad).toFloat() * inner),
                end = Offset(cx + cos(rad).toFloat() * outer, cy + sin(rad).toFloat() * outer),
                strokeWidth = size.minDimension * 0.028f,
                cap = StrokeCap.Round
            )
        }

        val eyeWidth = r * 0.94f
        val eyeHeight = r * 0.50f
        val eyePath = Path().apply {
            moveTo(cx - eyeWidth / 2f, cy)
            quadraticTo(cx, cy - eyeHeight, cx + eyeWidth / 2f, cy)
            quadraticTo(cx, cy + eyeHeight, cx - eyeWidth / 2f, cy)
            close()
        }
        drawPath(path = eyePath, color = ObsidianDeep)
        drawPath(
            path = eyePath,
            color = glowColor,
            style = Stroke(width = size.minDimension * 0.045f)
        )

        drawCircle(
            color = coreColor,
            radius = r * 0.18f,
            center = Offset(cx, cy),
            style = Stroke(width = size.minDimension * 0.036f)
        )
        drawCircle(
            color = glowColor,
            radius = r * 0.09f,
            center = Offset(cx, cy)
        )
        val dotSize = Size(r * 0.06f, r * 0.06f)
        drawOval(
            color = glowColor,
            topLeft = Offset(cx - r * 0.14f - dotSize.width / 2f, cy - dotSize.height / 2f),
            size = dotSize
        )
        drawOval(
            color = glowColor,
            topLeft = Offset(cx + r * 0.14f - dotSize.width / 2f, cy - dotSize.height / 2f),
            size = dotSize
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildArushiRenderEffect(
    shader: RuntimeShader,
    width: Float,
    height: Float,
    mouthOpen: Float,
    lipRound: Float,
    blink: Float,
    blush: Float,
    angry: Float
): androidx.compose.ui.graphics.RenderEffect {
    shader.setFloatUniform("iResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
    shader.setFloatUniform("uMouthOpen", mouthOpen)
    shader.setFloatUniform("uLipRound", lipRound)
    shader.setFloatUniform("uBlink", blink)
    shader.setFloatUniform("uBlush", blush)
    shader.setFloatUniform("uAngry", angry)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

@Composable
private fun FallbackFacialArticulationOverlay(
    mouthOpen: Float,
    blinkAmount: Float,
    blushAmount: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (blushAmount > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.22f * blushAmount), Color.Transparent),
                    center = Offset(size.width * 0.325f, size.height * 0.390f),
                    radius = size.width * 0.085f
                ),
                center = Offset(size.width * 0.325f, size.height * 0.390f),
                radius = size.width * 0.085f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.22f * blushAmount), Color.Transparent),
                    center = Offset(size.width * 0.505f, size.height * 0.348f),
                    radius = size.width * 0.085f
                ),
                center = Offset(size.width * 0.505f, size.height * 0.348f),
                radius = size.width * 0.085f
            )
        }

        if (mouthOpen > 0.04f) {
            val mx = size.width * 0.440f
            val my = size.height * 0.427f
            val mw = size.width * 0.068f
            val mh = size.height * (0.008f + mouthOpen * 0.024f)
            rotate(degrees = -15.4f, pivot = Offset(mx, my)) {
                drawOval(
                    color = Color(0xFF21070C).copy(alpha = (0.45f + mouthOpen * 0.45f).coerceIn(0f, 0.9f)),
                    topLeft = Offset(mx - mw / 2f, my - mh / 2f),
                    size = Size(mw, mh)
                )
            }
        }

        if (blinkAmount > 0.05f) {
            val lidColor = Color(0xFFA87B78).copy(alpha = blinkAmount * 0.72f)
            listOf(
                Offset(size.width * 0.344f, size.height * 0.328f),
                Offset(size.width * 0.465f, size.height * 0.294f)
            ).forEach { eye ->
                rotate(degrees = -15.4f, pivot = eye) {
                    drawOval(
                        color = lidColor,
                        topLeft = Offset(eye.x - size.width * 0.028f, eye.y - size.height * 0.014f),
                        size = Size(size.width * 0.056f, size.height * 0.028f * blinkAmount)
                    )
                }
            }
        }
    }
}
