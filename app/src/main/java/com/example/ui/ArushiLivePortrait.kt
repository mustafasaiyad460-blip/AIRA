package com.example.ui

import android.graphics.BitmapFactory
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
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AvatarCatalog
import com.example.data.CompanionCustomizationPrefs
import com.example.data.FaceLandmarks
import com.example.live.AssistantState
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.RoseGlow
import com.example.ui.theme.ShyRose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class ArushiEmotion(val label: String) {
    NORMAL("Natural"),
    HAPPY("Playful"),
    SHY("Shy & Blushing"),
    ANGRY("Feisty / Angry"),
    TEASING("Teasing")
}

private enum class ArushiPortraitPose {
    NORMAL,
    SHY,
    ANGRY
}

private const val ARUSHI_FACE_SHADER_SRC = """
    uniform shader content;
    uniform float2 iResolution;
    uniform float2 uImgSize;
    uniform float2 uLeftEye;
    uniform float2 uRightEye;
    uniform float2 uMouthCenter;
    uniform float2 uLeftCheek;
    uniform float2 uRightCheek;
    uniform float uMouthHalfW;
    uniform float uTiltRad;
    uniform float uMouthOpen;
    uniform float uLipRound;
    uniform float uBlink;
    uniform float uBlush;
    uniform float uAngry;
    uniform float uEnableFaceAnim;

    half4 main(float2 fragCoord) {
        float2 boxSize = max(iResolution, float2(1.0));
        float2 imgSize = max(uImgSize, float2(1.0));
        float imgAspect = imgSize.x / imgSize.y;

        // Exact ContentScale.Crop + Alignment.TopCenter mapping between Box pixels and [0..1] Image UV
        float cropScale = max(boxSize.x / imgSize.x, boxSize.y / imgSize.y);
        float2 dispSize = imgSize * cropScale;
        float2 cropOffset = float2((boxSize.x - dispSize.x) * 0.5, 0.0);

        float2 imgUv = (fragCoord - cropOffset) / dispSize;
        float2 sampleImgUv = imgUv;

        float c = cos(uTiltRad);
        float s = sin(uTiltRad);

        float cavityAlpha = 0.0;
        float teethFactor = 0.0;
        float lidCover = 0.0;
        float lashLine = 0.0;
        half3 sampledLidSkin = half3(0.76, 0.60, 0.56);

        if (uEnableFaceAnim > 0.5) {
            // 1. Anatomical Lip-Seam Parting (zero misaligned dot, zero nose distortion)
            float2 relM = imgUv - uMouthCenter;
            relM.x *= imgAspect;
            float2 mLoc = float2(relM.x * c + relM.y * s, -relM.x * s + relM.y * c);

            float jawRx = uMouthHalfW * (1.38 - uLipRound * 0.14);
            float jawRy = uMouthHalfW * 0.86;
            float2 normM = float2(mLoc.x / max(jawRx, 0.01), mLoc.y / max(jawRy, 0.01));
            float distM2 = dot(normM, normM);

            if (distM2 < 1.0 && uMouthOpen > 0.01) {
                float dNorm = sqrt(distM2);
                float falloff = smoothstep(1.0, 0.08, dNorm);
                float horizSpan = clamp(1.0 - (mLoc.x / max(uMouthHalfW * 1.15, 0.01)) * (mLoc.x / max(uMouthHalfW * 1.15, 0.01)), 0.0, 1.0);
                float horizCurve = pow(horizSpan, 0.72);

                // Lower lip drops cleanly when speaking; upper edge shifts minimally so nose stays locked
                float lowerShift = uMouthOpen * uMouthHalfW * 0.34 * falloff * horizCurve;
                float upperShift = uMouthOpen * uMouthHalfW * 0.07 * falloff * horizCurve;

                float dyDisp = 0.0;
                if (mLoc.y >= 0.0) {
                    dyDisp = -lowerShift * smoothstep(-0.002, uMouthHalfW * 0.25, mLoc.y);
                } else {
                    dyDisp = upperShift * smoothstep(-0.001, uMouthHalfW * 0.22, -mLoc.y);
                }
                float dxDisp = -mLoc.x * (uLipRound * 0.08 * falloff * uMouthOpen);

                float2 worldDisp = float2(dxDisp * c - dyDisp * s, dxDisp * s + dyDisp * c);
                worldDisp.x /= imgAspect;
                sampleImgUv += worldDisp;

                // Almond-shaped inner lip slit tapered to 0 at corners
                float slitSpan = uMouthHalfW * (0.94 - uLipRound * 0.12);
                if (abs(mLoc.x) < slitSpan) {
                    float cornerFactor = pow(clamp(1.0 - (mLoc.x / slitSpan) * (mLoc.x / slitSpan), 0.0, 1.0), 0.85);
                    float halfGap = uMouthOpen * uMouthHalfW * 0.22 * cornerFactor;
                    float shiftedY = mLoc.y - uMouthOpen * uMouthHalfW * 0.04;
                    if (halfGap > 0.0012 && abs(shiftedY) < halfGap * 1.25) {
                        cavityAlpha = smoothstep(halfGap * 1.15, halfGap * 0.30, abs(shiftedY)) * cornerFactor * smoothstep(0.05, 0.26, uMouthOpen);
                        float teethBand = smoothstep(halfGap * 0.65, 0.0, abs(shiftedY + halfGap * 0.42));
                        teethFactor = teethBand * smoothstep(0.28, 0.75, uMouthOpen) * 0.36;
                    }
                }
            }

            // 2. Real-Skin-Sampled Eye Blinking (smooth descending eyelid + crisp lash curve)
            if (uBlink > 0.015) {
                float eyeRx = uMouthHalfW * 0.72;
                float eyeRy = uMouthHalfW * 0.34;
                for (int i = 0; i < 2; i++) {
                    float2 eCenter = (i == 0) ? uLeftEye : uRightEye;
                    float2 eRel = imgUv - eCenter;
                    eRel.x *= imgAspect;
                    float2 eLoc = float2(eRel.x * c + eRel.y * s, -eRel.x * s + eRel.y * c);
                    float2 eNorm = float2(eLoc.x / max(eyeRx, 0.01), eLoc.y / max(eyeRy, 0.01));
                    float eDist2 = dot(eNorm, eNorm);

                    if (eDist2 < 1.05) {
                        float eyeMask = smoothstep(1.02, 0.45, sqrt(eDist2));
                        float lidBottomY = mix(-eyeRy * 1.05, eyeRy * 0.58, uBlink);

                        if (eLoc.y < lidBottomY) {
                            float insideLid = smoothstep(lidBottomY + eyeRy * 0.14, lidBottomY - eyeRy * 0.16, eLoc.y);
                            lidCover = max(lidCover, eyeMask * insideLid * smoothstep(0.04, 0.28, uBlink));

                            // Sample authentic upper eyelid skin tone just above this eye
                            float2 upOff = float2(s * eyeRy * 1.45 / imgAspect, -c * eyeRy * 1.45);
                            float2 skinCoord = (eCenter + upOff) * dispSize + cropOffset;
                            sampledLidSkin = content.eval(clamp(skinCoord, float2(1.0), boxSize - float2(1.0))).rgb;
                        }

                        // Subtle crisp lash line along closing lid edge
                        float lashDist = abs(eLoc.y - lidBottomY);
                        float lashBand = smoothstep(eyeRy * 0.16, 0.0, lashDist) * smoothstep(1.0, 0.25, abs(eLoc.x) / eyeRx);
                        lashLine = max(lashLine, lashBand * uBlink * 0.65);
                    }
                }
            }
        }

        float2 finalSampleCoord = clamp(sampleImgUv * dispSize + cropOffset, float2(0.5), boxSize - float2(0.5));
        half4 baseColor = content.eval(finalSampleCoord);

        if (cavityAlpha > 0.005) {
            half3 warmShadow = mix(baseColor.rgb * half3(0.38, 0.24, 0.26), half3(0.18, 0.05, 0.08), 0.72);
            half3 upperTeeth = half3(0.90, 0.84, 0.83);
            half3 mouthInterior = mix(warmShadow, upperTeeth, half(teethFactor));
            baseColor.rgb = mix(baseColor.rgb, mouthInterior, half(cavityAlpha * 0.82));
        }

        if (lidCover > 0.005) {
            baseColor.rgb = mix(baseColor.rgb, sampledLidSkin * half3(0.96, 0.94, 0.94), half(lidCover * 0.94));
        }

        if (lashLine > 0.005) {
            half3 lashDark = baseColor.rgb * half3(0.32, 0.25, 0.26);
            baseColor.rgb = mix(baseColor.rgb, lashDark, half(lashLine));
        }

        if (uBlush > 0.01 && uEnableFaceAnim > 0.5) {
            float dL = length((imgUv - uLeftCheek) * float2(imgAspect, 1.0));
            float dR = length((imgUv - uRightCheek) * float2(imgAspect, 1.0));
            float blushR = uMouthHalfW * 1.95;
            float blushField = smoothstep(blushR, blushR * 0.12, dL) + smoothstep(blushR, blushR * 0.12, dR);
            blushField = clamp(blushField, 0.0, 1.0);
            half3 roseTint = half3(0.96, 0.42, 0.54);
            baseColor.rgb = mix(baseColor.rgb, max(baseColor.rgb, roseTint) * half3(1.0, 0.85, 0.88), half(blushField * uBlush * 0.28));
        }

        if (uAngry > 0.01) {
            float edgeDist = length(imgUv - float2(0.5, 0.42));
            float rim = smoothstep(0.26, 0.75, edgeDist);
            baseColor.rgb = mix(baseColor.rgb, baseColor.rgb * half3(1.08, 0.88, 0.96) + half3(0.05, 0.0, 0.02), half(rim * uAngry * 0.45));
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
    customization: CompanionCustomizationPrefs = CompanionCustomizationPrefs(),
    modifier: Modifier = Modifier,
    edgeVignette: Boolean = true
) {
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

    val isCustomPhoto = customization.selectedAvatarId == AvatarCatalog.CUSTOM_PHOTO_ID &&
        !customization.customAvatarPath.isNullOrBlank()

    val customBitmap by produceState<ImageBitmap?>(initialValue = null, customization.customAvatarPath, isCustomPhoto) {
        value = if (isCustomPhoto) {
            withContext(Dispatchers.IO) {
                decodeSampledBitmap(customization.customAvatarPath!!)
            }
        } else {
            null
        }
    }

    val selectedAvatar = remember(customization.selectedAvatarId) {
        AvatarCatalog.findById(customization.selectedAvatarId)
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

    val targetPose = when (emotion) {
        ArushiEmotion.ANGRY -> ArushiPortraitPose.ANGRY
        ArushiEmotion.SHY -> ArushiPortraitPose.SHY
        else -> ArushiPortraitPose.NORMAL
    }

    val activeLandmarks: FaceLandmarks = remember(selectedAvatar, targetPose) {
        when (targetPose) {
            ArushiPortraitPose.ANGRY -> selectedAvatar.angryLandmarks ?: selectedAvatar.defaultLandmarks
            ArushiPortraitPose.SHY -> selectedAvatar.shyLandmarks ?: selectedAvatar.defaultLandmarks
            ArushiPortraitPose.NORMAL -> selectedAvatar.defaultLandmarks
        }
    }

    val syllableWave = (0.58f + 0.28f * sin(timeSec * 17.5f) + 0.14f * sin(timeSec * 29.0f)).coerceIn(0.18f, 1.0f)
    val mouthOpen = if (isAudioSpeaking && smoothSpeechRms > 0.025f) {
        (smoothSpeechRms * 1.12f * syllableWave).coerceIn(0f, 1f)
    } else {
        0f
    }
    val lipRound = ((sin(timeSec * 9.2f) + 1f) * 0.5f) * if (mouthOpen > 0.05f) 0.72f else 0f

    val blinkPhase = timeSec % 4.1f
    val blinkAmount = if (blinkPhase in 3.84f..4.04f) {
        val norm = (blinkPhase - 3.84f) / 0.20f
        sin(norm * PI).toFloat().pow(1.3f)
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

    val nodOffset = if (mouthOpen > 0.05f) sin(timeSec * 6.8f) * mouthOpen * 2.4f else 0f
    val angryShake = if (emotion == ArushiEmotion.ANGRY && mouthOpen > 0.1f) {
        sin(timeSec * 24f) * mouthOpen * 1.2f
    } else {
        0f
    }
    val presenceScale by animateFloatAsState(
        targetValue = when {
            isAudioSpeaking -> 1.036f
            assistantState == AssistantState.LISTENING -> 1.02f
            else -> 1.0f
        },
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "arushi_presence_scale"
    )
    val tiltTarget = when (emotion) {
        ArushiEmotion.SHY -> -2.0f
        ArushiEmotion.ANGRY -> 1.4f
        ArushiEmotion.TEASING, ArushiEmotion.HAPPY -> -1.1f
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
            emotion == ArushiEmotion.ANGRY -> RoseGlow
            emotion == ArushiEmotion.SHY -> ShyRose
            assistantState == AssistantState.SPEAKING -> NeonMagenta
            assistantState == AssistantState.LISTENING -> EmeraldOnline
            assistantState == AssistantState.CONNECTING -> AmberConnecting
            else -> ElectricViolet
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

    val shouldAnimateLandmarks = customization.faceAnimationEnabled && !isCustomPhoto && selectedAvatar.supportsFacialShader
    val imgWidthPx: Float
    val imgHeightPx: Float
    val loadedCustom = customBitmap
    if (isCustomPhoto && loadedCustom != null) {
        imgWidthPx = loadedCustom.width.toFloat().coerceAtLeast(1f)
        imgHeightPx = loadedCustom.height.toFloat().coerceAtLeast(1f)
    } else {
        imgWidthPx = 1024f
        imgHeightPx = 1024f
    }

    Box(
        modifier = modifier.background(ObsidianDeep),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val liveScale = presenceScale + breathSin * 0.008f + mouthOpen * 0.009f
                    scaleX = liveScale
                    scaleY = liveScale
                    translationY = (breathSin * 3.0f + nodOffset)
                    translationX = (swaySin * 2.0f + angryShake)
                    rotationZ = emotionTilt + swaySin * 0.65f
                    rotationY = swaySin * 1.2f + (if (emotion == ArushiEmotion.SHY) 2.0f else 0f)
                    rotationX = breathSin * 0.7f
                    cameraDistance = 14f * density

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null) {
                        renderEffect = buildArushiRenderEffect(
                            shader = runtimeShader,
                            boxWidth = size.width,
                            boxHeight = size.height,
                            imgWidth = imgWidthPx,
                            imgHeight = imgHeightPx,
                            landmarks = activeLandmarks,
                            mouthOpen = mouthOpen,
                            lipRound = lipRound,
                            blink = blinkAmount,
                            blush = blushAmount,
                            angry = angryAmount,
                            enableFaceAnim = shouldAnimateLandmarks
                        )
                    }
                }
        ) {
            if (isCustomPhoto && loadedCustom != null) {
                Image(
                    bitmap = loadedCustom,
                    contentDescription = stringResource(R.string.arushi_portrait_desc),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Crossfade(
                    targetState = Triple(selectedAvatar.id, targetPose, selectedAvatar.previewRes),
                    animationSpec = tween(380),
                    label = "avatar_expression_crossfade"
                ) { (_, pose, defaultRes) ->
                    val drawableRes = when (pose) {
                        ArushiPortraitPose.SHY -> selectedAvatar.shyRes ?: defaultRes
                        ArushiPortraitPose.ANGRY -> selectedAvatar.angryRes ?: defaultRes
                        ArushiPortraitPose.NORMAL -> defaultRes
                    }
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = stringResource(R.string.arushi_portrait_desc),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || runtimeShader == null) {
                FallbackFacialArticulationOverlay(
                    imgWidth = imgWidthPx,
                    imgHeight = imgHeightPx,
                    landmarks = activeLandmarks,
                    mouthOpen = mouthOpen,
                    blinkAmount = blinkAmount,
                    blushAmount = blushAmount,
                    enableFaceAnim = shouldAnimateLandmarks
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val auraStrength = (0.12f + activeLevel * 0.28f).coerceIn(0.08f, 0.42f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, auraColor.copy(alpha = auraStrength)),
                    center = Offset(size.width * 0.50f, size.height * 0.38f),
                    radius = size.maxDimension * 0.65f
                )
            )
            if (edgeVignette) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to ObsidianDeep,
                        0.10f to Color.Transparent,
                        0.90f to Color.Transparent,
                        1.0f to ObsidianDeep
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to ObsidianDeep.copy(alpha = 0.22f),
                        0.14f to Color.Transparent,
                        0.74f to Color.Transparent,
                        1.0f to ObsidianDeep
                    )
                )
            }
        }
    }
}

@Composable
fun ArushiEmblem(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(ElectricViolet, NeonMagenta)
                )
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "Aarushi emblem",
            tint = Color.White,
            modifier = Modifier.fillMaxSize(0.56f)
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildArushiRenderEffect(
    shader: RuntimeShader,
    boxWidth: Float,
    boxHeight: Float,
    imgWidth: Float,
    imgHeight: Float,
    landmarks: FaceLandmarks,
    mouthOpen: Float,
    lipRound: Float,
    blink: Float,
    blush: Float,
    angry: Float,
    enableFaceAnim: Boolean
): androidx.compose.ui.graphics.RenderEffect {
    shader.setFloatUniform("iResolution", boxWidth.coerceAtLeast(1f), boxHeight.coerceAtLeast(1f))
    shader.setFloatUniform("uImgSize", imgWidth.coerceAtLeast(1f), imgHeight.coerceAtLeast(1f))
    shader.setFloatUniform("uLeftEye", landmarks.leftEyeX, landmarks.leftEyeY)
    shader.setFloatUniform("uRightEye", landmarks.rightEyeX, landmarks.rightEyeY)
    shader.setFloatUniform("uMouthCenter", landmarks.mouthX, landmarks.mouthY)
    shader.setFloatUniform("uLeftCheek", landmarks.leftCheekX, landmarks.leftCheekY)
    shader.setFloatUniform("uRightCheek", landmarks.rightCheekX, landmarks.rightCheekY)
    shader.setFloatUniform("uMouthHalfW", landmarks.mouthHalfWidth)
    shader.setFloatUniform("uTiltRad", landmarks.tiltRadians)
    shader.setFloatUniform("uMouthOpen", mouthOpen)
    shader.setFloatUniform("uLipRound", lipRound)
    shader.setFloatUniform("uBlink", blink)
    shader.setFloatUniform("uBlush", blush)
    shader.setFloatUniform("uAngry", angry)
    shader.setFloatUniform("uEnableFaceAnim", if (enableFaceAnim) 1f else 0f)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

@Composable
private fun FallbackFacialArticulationOverlay(
    imgWidth: Float,
    imgHeight: Float,
    landmarks: FaceLandmarks,
    mouthOpen: Float,
    blinkAmount: Float,
    blushAmount: Float,
    enableFaceAnim: Boolean
) {
    if (!enableFaceAnim) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cropScale = max(size.width / imgWidth, size.height / imgHeight)
        val dispW = imgWidth * cropScale
        val dispH = imgHeight * cropScale
        val offX = (size.width - dispW) * 0.5f
        val offY = 0f

        fun toBox(uvX: Float, uvY: Float): Offset = Offset(offX + uvX * dispW, offY + uvY * dispH)
        val tiltDeg = (landmarks.tiltRadians * 180f / PI).toFloat()

        if (blushAmount > 0.01f) {
            val lCheek = toBox(landmarks.leftCheekX, landmarks.leftCheekY)
            val rCheek = toBox(landmarks.rightCheekX, landmarks.rightCheekY)
            val blushR = dispW * landmarks.mouthHalfWidth * 1.9f
            listOf(lCheek, rCheek).forEach { pt ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.22f * blushAmount), Color.Transparent),
                        center = pt,
                        radius = blushR
                    ),
                    center = pt,
                    radius = blushR
                )
            }
        }

        if (mouthOpen > 0.08f) {
            val mouthPos = toBox(landmarks.mouthX, landmarks.mouthY)
            val mw = dispW * landmarks.mouthHalfWidth * 1.65f
            val mh = dispW * landmarks.mouthHalfWidth * (0.08f + mouthOpen * 0.34f)
            rotate(degrees = tiltDeg, pivot = mouthPos) {
                drawOval(
                    color = Color(0xFF3A0E16).copy(alpha = (0.35f + mouthOpen * 0.40f).coerceIn(0f, 0.78f)),
                    topLeft = Offset(mouthPos.x - mw / 2f, mouthPos.y - mh / 2f),
                    size = Size(mw, mh)
                )
            }
        }

        if (blinkAmount > 0.12f) {
            val eyeW = dispW * landmarks.mouthHalfWidth * 1.35f
            val eyeH = dispW * landmarks.mouthHalfWidth * 0.42f * blinkAmount
            val lashColor = Color(0xFF28181D).copy(alpha = blinkAmount * 0.55f)
            listOf(
                toBox(landmarks.leftEyeX, landmarks.leftEyeY),
                toBox(landmarks.rightEyeX, landmarks.rightEyeY)
            ).forEach { eye ->
                rotate(degrees = tiltDeg, pivot = eye) {
                    drawLine(
                        color = lashColor,
                        start = Offset(eye.x - eyeW * 0.45f, eye.y + eyeH * 0.25f),
                        end = Offset(eye.x + eyeW * 0.45f, eye.y + eyeH * 0.25f),
                        strokeWidth = 2.4f
                    )
                }
            }
        }
    }
}

private fun decodeSampledBitmap(path: String): ImageBitmap? {
    val file = File(path)
    if (!file.exists()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()
}
