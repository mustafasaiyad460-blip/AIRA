package com.example.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioOutputMode
import com.example.live.AssistantState
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun ArushiAssistantOverlayContent(
    controller: ArushiOverlayController,
    isVisible: Boolean,
    onDismiss: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenFullApp: () -> Unit,
    onOpenAssistantSettings: () -> Unit
) {
    val assistantState by controller.assistantState.collectAsState()
    val transcript by controller.transcript.collectAsState()
    val errorMessage by controller.errorMessage.collectAsState()
    val requiresApiKey by controller.requiresApiKey.collectAsState()
    val micLevel by controller.micLevel.collectAsState()
    val speakerLevel by controller.speakerLevel.collectAsState()
    val isMicMuted by controller.isMicMuted.collectAsState()
    val hasMicPermission by controller.hasMicPermission.collectAsState()
    val audioRouteState by controller.audioRouteState.collectAsState()
    val capturedScreenAvailable by controller.capturedScreenAvailable.collectAsState()
    val shareScreenEnabled by controller.shareScreenEnabled.collectAsState()
    val screenSent by controller.screenSentForCurrentShow.collectAsState()
    val overlayNotice by controller.overlayNotice.collectAsState()
    val isQuickMenuOpen by controller.isQuickMenuOpen.collectAsState()

    val hasResponseContent = transcript.userHeard.isNotBlank() ||
        transcript.arushiSaid.isNotBlank() ||
        !errorMessage.isNullOrBlank() ||
        !overlayNotice.isNullOrBlank() ||
        !hasMicPermission ||
        requiresApiKey

    val isSpeaking = assistantState == AssistantState.SPEAKING || speakerLevel > 0.03f
    val isListening = assistantState == AssistantState.LISTENING && !isMicMuted

    val pillGlowColors = when {
        assistantState == AssistantState.ERROR -> listOf(CrimsonError, NeonMagenta, CrimsonError)
        isMicMuted -> listOf(ObsidianCardBorder, NeonViolet.copy(alpha = 0.65f), ObsidianCardBorder)
        isSpeaking -> listOf(NeonMagenta, LavenderGlow, ElectricViolet)
        isListening -> listOf(EmeraldOnline.copy(alpha = 0.9f), ElectricViolet, LavenderGlow)
        assistantState == AssistantState.CONNECTING -> listOf(AmberConnecting, ElectricViolet, LavenderGlow)
        else -> listOf(ElectricViolet, NeonMagenta, LavenderGlow)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isQuickMenuOpen) {
                    controller.dismissQuickMenu()
                } else {
                    onDismiss()
                }
            }
    ) {
        // Subtle bottom-only luminous atmospheric wash so background apps remain clearly visible
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ObsidianDeep.copy(alpha = 0.42f),
                                ObsidianDeep.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = isVisible,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(200)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(190)
            ) + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .windowInsetsPadding(WindowInsets(bottom = 14.dp, left = 16.dp, right = 16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Absorb clicks inside the overlay chrome */ },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Compact scrollable translucent response card (only when content exists)
                AnimatedVisibility(
                    visible = hasResponseContent,
                    enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 3 }),
                    exit = fadeOut(tween(140)) + slideOutVertically(targetOffsetY = { it / 3 })
                ) {
                    OverlayResponseCard(
                        userHeard = transcript.userHeard,
                        arushiSaid = transcript.arushiSaid,
                        errorMessage = errorMessage,
                        notice = overlayNotice,
                        hasMicPermission = hasMicPermission,
                        requiresApiKey = requiresApiKey,
                        assistantState = assistantState,
                        onRequestMicPermission = onRequestMicPermission,
                        onOpenFullApp = onOpenFullApp
                    )
                }

                // 2. Quick Actions Popover (+ button)
                AnimatedVisibility(
                    visible = isQuickMenuOpen,
                    enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f),
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Surface(
                        color = ObsidianDeep.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                        shadowElevation = 12.dp,
                        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            QuickActionRow(
                                icon = Icons.Rounded.Screenshot,
                                label = if (capturedScreenAvailable) "Ask about this screen" else "Share screen (enable in settings)",
                                accent = if (capturedScreenAvailable) LavenderGlow else TextMuted,
                                onClick = { controller.triggerShareScreenNow() }
                            )
                            QuickActionRow(
                                icon = if (audioRouteState.mode == AudioOutputMode.EARPHONE) {
                                    Icons.Rounded.Headset
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                label = if (audioRouteState.mode == AudioOutputMode.EARPHONE) {
                                    "Switch to Speaker"
                                } else {
                                    "Switch to Earphone"
                                },
                                accent = EmeraldOnline,
                                onClick = { controller.toggleAudioOutputMode() }
                            )
                            QuickActionRow(
                                icon = Icons.Rounded.Settings,
                                label = "Assistant Settings",
                                accent = TextSecondary,
                                onClick = onOpenAssistantSettings
                            )
                            QuickActionRow(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                label = "Open Full App",
                                accent = LavenderGlow,
                                onClick = onOpenFullApp
                            )
                        }
                    }
                }

                // 3. Optional compact floating chip above pill ("Ask about this screen" / "Share screen with Live")
                Surface(
                    color = if (shareScreenEnabled || screenSent) {
                        ElectricViolet.copy(alpha = 0.34f)
                    } else {
                        ObsidianDeep.copy(alpha = 0.84f)
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (shareScreenEnabled || screenSent) {
                            LavenderGlow.copy(alpha = 0.9f)
                        } else {
                            ObsidianCardBorder.copy(alpha = 0.9f)
                        }
                    ),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { controller.toggleShareScreen() }
                        .testTag("overlay_screen_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (screenSent) Icons.Rounded.AutoAwesome else Icons.Rounded.Screenshot,
                            contentDescription = "Ask about this screen",
                            tint = if (shareScreenEnabled || screenSent) LavenderGlow else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                screenSent -> "Screen shared with Live"
                                shareScreenEnabled -> "Sharing screen…"
                                capturedScreenAvailable -> "Ask about this screen"
                                else -> "Share screen with Live"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (shareScreenEnabled || screenSent) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4. Main Gemini-style dark translucent glowing pill
                val plusRotation by animateFloatAsState(
                    targetValue = if (isQuickMenuOpen) 45f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "plus_rotation"
                )

                Surface(
                    color = ObsidianDeep.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(38.dp),
                    border = BorderStroke(
                        width = 1.6.dp,
                        brush = Brush.horizontalGradient(pillGlowColors)
                    ),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .testTag("overlay_bottom_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Left: '+' Quick Actions button
                        IconButton(
                            onClick = { controller.toggleQuickMenu() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(ObsidianCard.copy(alpha = 0.85f))
                                .testTag("overlay_plus_button")
                        ) {
                            Icon(
                                imageVector = if (isQuickMenuOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = "Quick actions",
                                tint = TextPrimary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .rotate(plusRotation)
                            )
                        }

                        // Center: Live reactive waveform / dot equalizer
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            OverlayDotWaveform(
                                assistantState = assistantState,
                                isMicMuted = isMicMuted,
                                micLevel = micLevel,
                                speakerLevel = speakerLevel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                            )
                            Text(
                                text = when {
                                    !hasMicPermission -> "Tap Mic to allow audio"
                                    requiresApiKey -> "Add Gemini key in app"
                                    isMicMuted -> "Muted • tap mic to talk"
                                    assistantState == AssistantState.CONNECTING -> "Connecting…"
                                    assistantState == AssistantState.SPEAKING -> "Arushi is speaking"
                                    assistantState == AssistantState.LISTENING -> "Listening…"
                                    assistantState == AssistantState.ERROR -> "Tap mic to retry"
                                    else -> "Ready to listen"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    assistantState == AssistantState.ERROR -> CrimsonError
                                    isMicMuted -> TextMuted
                                    isSpeaking -> LavenderGlow
                                    isListening -> EmeraldOnline
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Right: Circular glowing Microphone toggle button
                        val micBgBrush = when {
                            assistantState == AssistantState.ERROR -> Brush.radialGradient(
                                listOf(CrimsonError, Color(0xFF991B1B))
                            )
                            isMicMuted || !hasMicPermission -> Brush.radialGradient(
                                listOf(ObsidianCard, ObsidianDeep)
                            )
                            isSpeaking -> Brush.radialGradient(
                                listOf(NeonMagenta, ElectricViolet)
                            )
                            else -> Brush.radialGradient(
                                listOf(ElectricViolet, NeonViolet)
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(micBgBrush)
                                .clickable {
                                    if (!hasMicPermission) {
                                        onRequestMicPermission()
                                    } else {
                                        controller.toggleMicrophoneButton()
                                    }
                                }
                                .testTag("overlay_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isMicMuted || !hasMicPermission) {
                                    Icons.Rounded.MicOff
                                } else {
                                    Icons.Rounded.Mic
                                },
                                contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone",
                                tint = if (isMicMuted) TextMuted else TextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayResponseCard(
    userHeard: String,
    arushiSaid: String,
    errorMessage: String?,
    notice: String?,
    hasMicPermission: Boolean,
    requiresApiKey: Boolean,
    assistantState: AssistantState,
    onRequestMicPermission: () -> Unit,
    onOpenFullApp: () -> Unit
) {
    Surface(
        color = ObsidianDeep.copy(alpha = 0.88f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            1.dp,
            when {
                !errorMessage.isNullOrBlank() -> CrimsonError.copy(alpha = 0.65f)
                else -> ObsidianCardBorder.copy(alpha = 0.9f)
            }
        ),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 210.dp)
            .testTag("overlay_response_card")
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hasMicPermission) {
                Text(
                    text = "Microphone permission needed",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Allow microphone access so Arushi can hear you right over any screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onRequestMicPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricViolet,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Allow Microphone")
                }
            } else if (requiresApiKey) {
                Text(
                    text = "Gemini API Key Needed",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Open Arushi once to add your Gemini API key, then long-press Power anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onOpenFullApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricViolet,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Arushi")
                }
            }

            if (userHeard.isNotBlank()) {
                Text(
                    text = "You: $userHeard",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            if (arushiSaid.isNotBlank()) {
                Text(
                    text = arushiSaid,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonError
                )
            } else if (!notice.isNullOrBlank() && assistantState != AssistantState.ERROR) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = LavenderGlow
                )
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OverlayDotWaveform(
    assistantState: AssistantState,
    isMicMuted: Boolean,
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

    val isSpeaking = assistantState == AssistantState.SPEAKING || speakerLevel > 0.025f
    val rawLevel = when {
        isMicMuted -> 0.02f
        isSpeaking -> speakerLevel
        assistantState == AssistantState.LISTENING -> micLevel
        assistantState == AssistantState.CONNECTING -> 0.28f
        else -> 0.06f
    }
    val smoothLevel by animateFloatAsState(
        targetValue = rawLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.68f),
        label = "overlay_wave_level"
    )

    val primaryColor = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        isMicMuted -> TextMuted.copy(alpha = 0.55f)
        isSpeaking -> NeonMagenta
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> ElectricViolet
    }
    val secondaryColor = when {
        isMicMuted -> ObsidianCardBorder
        isSpeaking -> LavenderGlow
        else -> ElectricViolet
    }

    Canvas(modifier = modifier) {
        val barCount = 15
        val dotSize = (size.height * 0.24f).coerceAtLeast(5f)
        val spacing = ((size.width - barCount * dotSize) / (barCount - 1)).coerceAtLeast(4f)
        val totalWidth = barCount * dotSize + (barCount - 1) * spacing
        val startX = (size.width - totalWidth) / 2f
        val centerY = size.height / 2f
        val centerIdx = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val dist = abs(i - centerIdx) / centerIdx
            val envelope = (1f - dist * dist * 0.68f).coerceIn(0.28f, 1f)
            val ripple = (sin(phase * 6.5f + i * 0.62f) * 0.55f +
                sin(phase * 9.8f - i * 0.42f + PI.toFloat() * 0.3f) * 0.45f + 1f) * 0.5f

            val targetFraction = if (isMicMuted) {
                0.22f
            } else if (isSpeaking || assistantState == AssistantState.LISTENING) {
                (0.26f + smoothLevel * 0.92f) * (0.38f + ripple * 0.62f)
            } else if (assistantState == AssistantState.CONNECTING) {
                0.28f + ripple * 0.42f
            } else {
                0.22f + ripple * 0.14f
            }

            val barHeight = (size.height * targetFraction * envelope).coerceIn(dotSize, size.height * 0.92f)
            val x = startX + i * (dotSize + spacing)
            val y = centerY - barHeight / 2f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(primaryColor, secondaryColor),
                    startY = y,
                    endY = y + barHeight
                ),
                topLeft = Offset(x, y),
                size = Size(dotSize, barHeight),
                cornerRadius = CornerRadius(dotSize / 2f, dotSize / 2f)
            )
        }
    }
}
