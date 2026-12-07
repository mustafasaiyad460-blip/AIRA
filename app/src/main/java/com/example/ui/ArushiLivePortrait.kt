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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.live.AssistantState
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RoseGlow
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

private enum class PortraitAsset {
    NORMAL,
    SHY,
    ANGRY
}

// AGSL shader for photorealistic real-time lip-sync, eye blinking, blush glow & mood lighting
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

        // Calibrated landmarks in 720x688 studio portrait
        float2 mouthCenter = float2(0.440, 0.427);
        float theta = -0.27; // face tilt angle in radians
        float c = cos(theta);
        float s = sin(theta);

        // Transform into mouth-aligned space
        float2 rel = uv - mouthCenter;
        rel.x *= aspect;
        float2 mLocal = float2(rel.x * c + rel.y * s, -rel.x * s + rel.y * c);

        float2 sampleUv = uv;
        float mouthMask = 0.0;
        float cavityShadow = 0.0;
        float teethHighlight = 0.0;

        // Elliptical mouth & jaw articulation field
        float rx = 0.056 - (uLipRound * 0.012);
        float ry = 0.044 + (uMouthOpen * 0.020);
        float2 normM = float2(mLocal.x / rx, mLocal.y / ry);
        float distM2 = dot(normM, normM);

        if (distM2 < 1.0 && uMouthOpen > 0.005) {
            float falloff = smoothstep(1.0, 0.05, sqrt(distM2));
            float horizCurve = smoothstep(1.0, 0.0, abs(mLocal.x) / 0.048);

            // Part lips: move lower jaw/lip downward on screen (sample slightly upward in UV)
            float lowerDrop = uMouthOpen * 0.019 * falloff * horizCurve;
            float upperLift = uMouthOpen * 0.006 * falloff * horizCurve;

            float dyDisp = 0.0;
            if (mLocal.y >= 0.0) {
                dyDisp = -lowerDrop * smoothstep(0.0, 0.012, mLocal.y + 0.003);
            } else {
                dyDisp = upperLift * smoothstep(0.0, 0.010, -mLocal.y + 0.002);
            }

            // Slight horizontal lip corner draw on rounded vowels
            float dxDisp = -mLocal.x * (uLipRound * 0.10 * falloff * uMouthOpen);

            // Rotate displacement back to screen UV space
            float2 worldDisp = float2(dxDisp * c - dyDisp * s, dxDisp * s + dyDisp * c);
            worldDisp.x /= aspect;
            sampleUv += worldDisp;

            // Compute oral cavity interior gap
            float halfGap = uMouthOpen * 0.0115 * horizCurve;
            float absY = abs(mLocal.y - uMouthOpen * 0.002);
            if (halfGap > 0.0012 && abs(mLocal.x) < 0.036) {
                float gapEdge = smoothstep(halfGap, halfGap * 0.25, absY);
                float cornerFade = smoothstep(0.036, 0.016, abs(mLocal.x));
                cavityShadow = gapEdge * cornerFade * smoothstep(0.03, 0.22, uMouthOpen);

                // Subtle soft upper teeth gleam near top of open mouth
                float teethBand = smoothstep(0.004, 0.0, abs(mLocal.y + halfGap * 0.35));
                teethHighlight = teethBand * cornerFade * smoothstep(0.32, 0.78, uMouthOpen) * 0.32;
            }
        }

        // Natural eye blink displacement (subtle upper eyelid closure)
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

        // Blend inner oral cavity & subtle upper teeth depth when lips open
        if (cavityShadow > 0.001) {
            half3 mouthDark = half3(0.11, 0.03, 0.05);
            half3 teethCol = half3(0.84, 0.78, 0.79);
            half3 interior = mix(mouthDark, teethCol, half(teethHighlight));
            baseColor.rgb = mix(baseColor.rgb, interior, half(cavityShadow * 0.90));
        }

        // Soft warm skin tone eyelid veil at peak blink
        if (eyeLidMix > 0.01) {
            half3 lidTone = half3(0.68, 0.50, 0.50);
            baseColor.rgb = mix(baseColor.rgb, lidTone, half(eyeLidMix * 0.55));
        }

        // Extra warm rosy cheek glow when blushing / shy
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

        // Subtle dramatic crimson-violet mood grade when angry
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
    modifier: Modifier = Modifier
) {
    // Frame-accurate animation clock for natural breathing, blinking, and lip-sync articulation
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

    val targetAsset = when (emotion) {
        ArushiEmotion.ANGRY -> PortraitAsset.ANGRY
        ArushiEmotion.SHY -> PortraitAsset.SHY
        else -> PortraitAsset.NORMAL
    }

    val isAudioSpeaking = assistantState == AssistantState.SPEAKING || speakerLevel > 0.02f

    // Smooth real-time speech RMS envelope
    val smoothSpeechRms by animateFloatAsState(
        targetValue = if (isAudioSpeaking) speakerLevel else 0f,
        animationSpec = spring(stiffness = 680f, dampingRatio = 0.72f),
        label = "speech_rms"
    )
    val smoothMicRms by animateFloatAsState(
        targetValue = if (assistantState == AssistantState.LISTENING) micLevel else 0f,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.8f),
        label = "mic_rms"
    )

    // Natural speech lip-sync combining actual AudioTrack RMS with syllable-cadence articulation
    val syllableWave = (0.64f + 0.24f * sin(timeSec * 16.5f) + 0.12f * sin(timeSec * 27.3f)).coerceIn(0.25f, 1.0f)
    val mouthOpen = if (isAudioSpeaking && smoothSpeechRms > 0.025f) {
        (smoothSpeechRms * 1.18f * syllableWave).coerceIn(0f, 1f)
    } else {
        0f
    }
    val lipRound = ((sin(timeSec * 9.2f) + 1f) * 0.5f) * if (mouthOpen > 0.05f) 0.8f else 0f

    // Organic natural eye blink every ~3.8 seconds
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
        label = "blush_amount"
    )
    val angryAmount by animateFloatAsState(
        targetValue = if (emotion == ArushiEmotion.ANGRY) 1f else 0f,
        animationSpec = tween(420),
        label = "angry_amount"
    )

    // Living presence: subtle breathing, head tilt, micro-nods while talking, attentive lean when listening
    val breathSin = sin(timeSec * 1.55f)
    val swaySin = sin(timeSec * 0.72f)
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
        label = "presence_scale"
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
        label = "emotion_tilt"
    )

    val auraColor by animateColorAsState(
        targetValue = when {
            assistantState == AssistantState.ERROR -> CrimsonError
            emotion == ArushiEmotion.ANGRY -> Color(0xFFFF3B5C)
            emotion == ArushiEmotion.SHY -> RoseGlow
            assistantState == AssistantState.SPEAKING -> NeonMagenta
            assistantState == AssistantState.LISTENING -> EmeraldOnline
            assistantState == AssistantState.CONNECTING -> AmberConnecting
            else -> ElectricViolet
        },
        animationSpec = tween(420),
        label = "aura_color"
    )

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(ARUSHI_FACE_SHADER_SRC) }.getOrNull()
        } else {
            null
        }
    }

    val activeLevel = when {
        isAudioSpeaking -> smoothSpeechRms
        assistantState == AssistantState.LISTENING -> smoothMicRms
        else -> 0f
    }

    Box(
        modifier = modifier
            .aspectRatio(720f / 688f)
            .shadow(
                elevation = (22 + activeLevel * 18).dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = auraColor,
                spotColor = auraColor
            )
            .clip(RoundedCornerShape(30.dp))
            .background(ObsidianDeep)
            .border(
                width = (1.5f + activeLevel * 1.5f).dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        auraColor.copy(alpha = 0.78f),
                        ElectricViolet.copy(alpha = 0.45f),
                        auraColor.copy(alpha = 0.68f)
                    )
                ),
                shape = RoundedCornerShape(30.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Living portrait layer with real-time 3D presence + GPU lip-sync & blink shader
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val liveScale = presenceScale + breathSin * 0.008f + mouthOpen * 0.010f
                    scaleX = liveScale
                    scaleY = liveScale
                    translationY = (breathSin * 3.5f + nodOffset)
                    translationX = (swaySin * 2.5f + angryShake)
                    rotationZ = emotionTilt + swaySin * 0.85f
                    rotationY = swaySin * 1.6f + (if (emotion == ArushiEmotion.SHY) 2.5f else 0f)
                    rotationX = breathSin * 0.9f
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
                    PortraitAsset.NORMAL -> R.drawable.arushi_normal
                    PortraitAsset.SHY -> R.drawable.arushi_shy
                    PortraitAsset.ANGRY -> R.drawable.arushi_angry
                }
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = stringResource(R.string.arushi_portrait_desc),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Fallback facial articulation overlay for API < 33 devices
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || runtimeShader == null) {
                FallbackFacialArticulationOverlay(
                    mouthOpen = mouthOpen,
                    blinkAmount = blinkAmount,
                    blushAmount = blushAmount
                )
            }
        }

        // Studio depth vignette + live voice rim-light glow around frame
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        ObsidianDeep.copy(alpha = 0.62f)
                    ),
                    startY = size.height * 0.55f,
                    endY = size.height
                )
            )
            if (activeLevel > 0.02f || emotion == ArushiEmotion.SHY || emotion == ArushiEmotion.ANGRY) {
                val glowAlpha = (0.10f + activeLevel * 0.24f).coerceIn(0.08f, 0.36f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, auraColor.copy(alpha = glowAlpha)),
                        center = Offset(size.width * 0.44f, size.height * 0.40f),
                        radius = size.maxDimension * 0.65f
                    )
                )
            }
        }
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
