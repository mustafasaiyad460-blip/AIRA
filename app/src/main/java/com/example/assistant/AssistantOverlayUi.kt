package com.example.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioOutputMode
import com.example.live.AssistantState
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CyanGlow = Color(0xFF22D3EE)

@Composable
fun ArushiAssistantOverlayContent(
    controller: ArushiOverlayController,
    isVisible: Boolean,
    onDismiss: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenFullApp: (sessionId: String?, draftText: String?) -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onSheetTopChanged: (Int) -> Unit = {}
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
    val assistScreenText by controller.assistScreenText.collectAsState()
    val shareScreenEnabled by controller.shareScreenEnabled.collectAsState()
    val screenSent by controller.screenSentForCurrentShow.collectAsState()
    val overlayNotice by controller.overlayNotice.collectAsState()
    val isTypeModeOpen by controller.isTypeModeOpen.collectAsState()
    val isSendingText by controller.isSendingText.collectAsState()
    val currentSessionId by controller.currentSessionId.collectAsState()

    val hasScreenContext = capturedScreenAvailable || !assistScreenText.isNullOrBlank()
    val isSpeaking = assistantState == AssistantState.SPEAKING || speakerLevel > 0.03f
    val isStandby = assistantState == AssistantState.STANDBY
    val isListening = assistantState == AssistantState.LISTENING && !isMicMuted
    val isThinking = isSendingText || assistantState == AssistantState.CONNECTING

    val hasMessageContent = transcript.userHeard.isNotBlank() ||
        transcript.arushiSaid.isNotBlank() ||
        !errorMessage.isNullOrBlank() ||
        !overlayNotice.isNullOrBlank() ||
        !hasMicPermission ||
        requiresApiKey

    var draftText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragOffsetY by animateFloatAsState(
        targetValue = rawDragOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
        label = "sheet_drag_offset"
    )
    val dismissThresholdPx = with(LocalDensity.current) { 105.dp.toPx() }
    val openAppThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val maxUpRubberBandPx = with(LocalDensity.current) { 96.dp.toPx() }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            rawDragOffsetY = 0f
        } else {
            draftText = ""
        }
    }

    val topGlowColors = when {
        assistantState == AssistantState.ERROR -> listOf(CrimsonError, NeonMagenta, CrimsonError)
        isSpeaking -> listOf(NeonMagenta, LavenderGlow, CyanGlow)
        isListening -> listOf(CyanGlow, ElectricViolet, EmeraldOnline)
        isStandby -> listOf(AmberConnecting.copy(alpha = 0.75f), ElectricViolet, ObsidianCardBorder)
        isThinking -> listOf(CyanGlow, AmberConnecting, ElectricViolet)
        isMicMuted -> listOf(ObsidianCardBorder, ElectricViolet.copy(alpha = 0.55f), ObsidianCardBorder)
        else -> listOf(CyanGlow, ElectricViolet, NeonMagenta)
    }

    val stateLabel = when {
        !hasMicPermission -> "Microphone needed"
        requiresApiKey -> "Setup needed"
        assistantState == AssistantState.ERROR -> "Tap mic to retry"
        isSendingText -> "Thinking…"
        assistantState == AssistantState.CONNECTING -> "Connecting…"
        isSpeaking -> "Speaking • Tap to stop"
        isStandby -> "Standby • Tap to resume"
        isMicMuted -> "Muted • Tap mic"
        assistantState == AssistantState.LISTENING -> "Listening…"
        else -> "Ready"
    }

    val stateColor = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        isSpeaking -> LavenderGlow
        isListening -> CyanGlow
        isStandby || isThinking -> AmberConnecting
        else -> TextSecondary
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft top scrim over background app — tapping above the sheet dismisses cleanly
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(170)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianDeep.copy(alpha = 0.14f),
                                ObsidianDeep.copy(alpha = 0.28f),
                                ObsidianDeep.copy(alpha = 0.52f)
                            )
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() }
                    .testTag("overlay_scrim_dismiss")
            )
        }

        // Compact floating bottom sheet anchored at the bottom (Gemini / ChatGPT / Claude style)
        AnimatedVisibility(
            visible = isVisible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(190)
            ) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .offset { IntOffset(0, animatedDragOffsetY.roundToInt()) }
                    .onGloballyPositioned { coords ->
                        onSheetTopChanged(coords.positionInRoot().y.roundToInt().coerceAtLeast(0))
                    }
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xF5131422),
                                Color(0xFC0A0B14)
                            )
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        // Crisp glowing cyan/violet top edge border matching the rounded top corners
                        val radiusPx = 28.dp.toPx()
                        val strokePx = 1.6.dp.toPx()
                        drawRoundRect(
                            brush = Brush.horizontalGradient(topGlowColors),
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(size.width - strokePx, size.height + radiusPx),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = strokePx)
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Absorb taps inside the bottom sheet */ }
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag("overlay_bottom_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 8.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Bidirectional drag handle: swipe up opens full app (with handoff), swipe down dismisses
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(currentSessionId, draftText) {
                                val velocityTracker = VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        velocityTracker.resetTracking()
                                    },
                                    onDragEnd = {
                                        val velocityY = velocityTracker.calculateVelocity().y
                                        when {
                                            rawDragOffsetY < -openAppThresholdPx || (velocityY < -800f && rawDragOffsetY < -12f) -> {
                                                val handoffSession = currentSessionId.takeIf { it.isNotBlank() }
                                                val handoffDraft = draftText.trim().takeIf { it.isNotEmpty() }
                                                rawDragOffsetY = 0f
                                                onOpenFullApp(handoffSession, handoffDraft)
                                            }
                                            rawDragOffsetY > dismissThresholdPx || (velocityY > 1100f && rawDragOffsetY > 24f) -> {
                                                rawDragOffsetY = 0f
                                                onDismiss()
                                            }
                                            else -> {
                                                rawDragOffsetY = 0f
                                            }
                                        }
                                    },
                                    onDragCancel = { rawDragOffsetY = 0f },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val proposed = rawDragOffsetY + dragAmount
                                        rawDragOffsetY = if (proposed < 0f) {
                                            // Soft rubber-band resistance while pulling up toward full app
                                            val damped = proposed * 0.72f
                                            damped.coerceAtLeast(-maxUpRubberBandPx)
                                        } else {
                                            proposed
                                        }
                                    }
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    onOpenFullApp(
                                        currentSessionId.takeIf { it.isNotBlank() },
                                        draftText.trim().takeIf { it.isNotEmpty() }
                                    )
                                }
                                .testTag("overlay_drag_handle_open_app"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(4.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (rawDragOffsetY < -12f) CyanGlow.copy(alpha = 0.9f)
                                        else TextMuted.copy(alpha = 0.55f)
                                    )
                            )
                            Text(
                                text = stringResource(R.string.overlay_swipe_up_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rawDragOffsetY < -12f) CyanGlow else TextMuted.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlowingVoiceOrb(
                                assistantState = assistantState,
                                isMicMuted = isMicMuted,
                                micLevel = micLevel,
                                speakerLevel = speakerLevel,
                                modifier = Modifier.size(40.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stateLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = stateColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    CompactAudioBars(
                                        assistantState = assistantState,
                                        isMicMuted = isMicMuted,
                                        micLevel = micLevel,
                                        speakerLevel = speakerLevel,
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(16.dp)
                                    )
                                }
                                Text(
                                    text = if (audioRouteState.mode == AudioOutputMode.EARPHONE) {
                                        "Arushi • Earphone"
                                    } else {
                                        "Arushi • Speaker"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Screen chip shown cleanly when assist text or screenshot was received
                            if (hasScreenContext) {
                                Surface(
                                    color = if (shareScreenEnabled || screenSent) {
                                        ElectricViolet.copy(alpha = 0.36f)
                                    } else {
                                        ObsidianCard.copy(alpha = 0.9f)
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        1.dp,
                                        if (shareScreenEnabled || screenSent) CyanGlow.copy(alpha = 0.85f) else ObsidianCardBorder
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable { controller.toggleShareScreen() }
                                        .testTag("overlay_screen_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (screenSent) Icons.Rounded.AutoAwesome else Icons.Rounded.Screenshot,
                                            contentDescription = "Ask about this screen",
                                            tint = if (shareScreenEnabled || screenSent) CyanGlow else LavenderGlow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (screenSent) "Shared" else "Screen",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live transcript & streaming AI response area (expands smoothly up to max height)
                    AnimatedVisibility(
                        visible = hasMessageContent,
                        enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
                    ) {
                        OverlayTranscriptArea(
                            userHeard = transcript.userHeard,
                            arushiSaid = transcript.arushiSaid,
                            errorMessage = errorMessage,
                            notice = overlayNotice,
                            hasMicPermission = hasMicPermission,
                            requiresApiKey = requiresApiKey,
                            assistantState = assistantState,
                            onRequestMicPermission = onRequestMicPermission,
                            onOpenFullApp = {
                                onOpenFullApp(
                                    currentSessionId.takeIf { it.isNotBlank() },
                                    draftText.trim().takeIf { it.isNotEmpty() }
                                )
                            }
                        )
                    }

                    // Optional compact text input when user taps "Type"
                    AnimatedVisibility(
                        visible = isTypeModeOpen,
                        enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
                    ) {
                        val sendCurrentDraft: () -> Unit = {
                            val trimmed = draftText.trim()
                            if (trimmed.isNotEmpty()) {
                                controller.sendTypedPrompt(trimmed)
                                draftText = ""
                                keyboardController?.hide()
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                placeholder = {
                                    Text(
                                        text = "Ask Arushi…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { sendCurrentDraft() }),
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanGlow.copy(alpha = 0.85f),
                                    unfocusedBorderColor = ObsidianCardBorder,
                                    focusedContainerColor = ObsidianCard.copy(alpha = 0.85f),
                                    unfocusedContainerColor = ObsidianCard.copy(alpha = 0.72f),
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = CyanGlow
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overlay_type_input")
                            )

                            IconButton(
                                onClick = sendCurrentDraft,
                                enabled = draftText.isNotBlank() && !isSendingText,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (draftText.isNotBlank()) ElectricViolet else ObsidianCard
                                    )
                                    .testTag("overlay_send_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (draftText.isNotBlank()) TextPrimary else TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Clean bottom action bar (Speaker/Earphone, Type, Mic hero, Settings, Open Full App)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Speaker / Earphone output toggle
                        OverlayActionIconButton(
                            icon = if (audioRouteState.mode == AudioOutputMode.EARPHONE) {
                                Icons.Rounded.Headset
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (audioRouteState.mode == AudioOutputMode.EARPHONE) {
                                "Switch to speaker"
                            } else {
                                "Switch to earphone"
                            },
                            tint = if (audioRouteState.mode == AudioOutputMode.EARPHONE) CyanGlow else TextSecondary,
                            active = audioRouteState.mode == AudioOutputMode.EARPHONE,
                            onClick = { controller.toggleAudioOutputMode() },
                            testTag = "overlay_audio_mode_button"
                        )

                        // Type toggle
                        OverlayActionIconButton(
                            icon = Icons.Rounded.Keyboard,
                            contentDescription = if (isTypeModeOpen) "Hide keyboard input" else "Type a question",
                            tint = if (isTypeModeOpen) CyanGlow else TextSecondary,
                            active = isTypeModeOpen,
                            onClick = { controller.toggleTypeMode() },
                            testTag = "overlay_type_toggle_button"
                        )

                        // Center glowing Mic toggle
                        val micBgBrush = when {
                            assistantState == AssistantState.ERROR -> Brush.radialGradient(
                                listOf(CrimsonError, Color(0xFF991B1B))
                            )
                            isMicMuted || !hasMicPermission -> Brush.radialGradient(
                                listOf(ObsidianCard, Color(0xFF1A1B2E))
                            )
                            isSpeaking -> Brush.radialGradient(
                                listOf(NeonMagenta, ElectricViolet)
                            )
                            else -> Brush.radialGradient(
                                listOf(CyanGlow, ElectricViolet)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = 1.4.dp,
                                color = when {
                                    assistantState == AssistantState.ERROR -> CrimsonError
                                    isMicMuted -> ObsidianCardBorder
                                    else -> Color.White.copy(alpha = 0.25f)
                                }
                            ),
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(56.dp)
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
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isMicMuted || !hasMicPermission) {
                                        Icons.Rounded.MicOff
                                    } else {
                                        Icons.Rounded.Mic
                                    },
                                    contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone",
                                    tint = if (isMicMuted || !hasMicPermission) TextMuted else Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        // Assistant Settings
                        OverlayActionIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Default assistant settings",
                            tint = TextSecondary,
                            active = false,
                            onClick = onOpenAssistantSettings,
                            testTag = "overlay_settings_button"
                        )

                        // Open Full App
                        OverlayActionIconButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open full Arushi app",
                            tint = LavenderGlow,
                            active = false,
                            onClick = {
                                onOpenFullApp(
                                    currentSessionId.takeIf { it.isNotBlank() },
                                    draftText.trim().takeIf { it.isNotEmpty() }
                                )
                            },
                            testTag = "overlay_open_app_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(
                if (active) ElectricViolet.copy(alpha = 0.28f) else ObsidianCard.copy(alpha = 0.72f)
            )
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun OverlayTranscriptArea(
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
        color = ObsidianCard.copy(alpha = 0.58f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (!errorMessage.isNullOrBlank()) CrimsonError.copy(alpha = 0.6f) else ObsidianCardBorder.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .testTag("overlay_response_card")
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hasMicPermission) {
                Text(
                    text = "Allow microphone access so Arushi can listen right over any app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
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
                    text = "Open Arushi once to connect your Gemini API key, then hold Power anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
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
                    color = CyanGlow
                )
            }
        }
    }
}

@Composable
private fun GlowingVoiceOrb(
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
        isMicMuted -> 0f
        isSpeaking -> speakerLevel
        assistantState == AssistantState.LISTENING -> micLevel
        assistantState == AssistantState.CONNECTING -> 0.35f
        else -> 0.08f
    }
    val smoothLevel by animateFloatAsState(
        targetValue = rawLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "orb_level"
    )

    val outerColor = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        isMicMuted -> TextMuted.copy(alpha = 0.35f)
        isSpeaking -> NeonMagenta
        assistantState == AssistantState.LISTENING -> CyanGlow
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> ElectricViolet
    }
    val innerColor = when {
        isMicMuted -> ObsidianCard
        isSpeaking -> LavenderGlow
        else -> ElectricViolet
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.30f
        val pulse = (sin(phase * 4.2f) * 0.5f + 0.5f) * 0.08f
        val radius = baseRadius * (1f + pulse + smoothLevel * 0.28f)

        // Outer halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(outerColor.copy(alpha = 0.55f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.52f
            ),
            radius = size.minDimension * 0.52f,
            center = center
        )

        // Rotating accent ring
        val angleRad = phase * 2.2f
        val dotOffset = Offset(
            x = center.x + cos(angleRad) * (radius + 3.dp.toPx()),
            y = center.y + sin(angleRad) * (radius + 3.dp.toPx())
        )
        drawCircle(
            color = outerColor.copy(alpha = 0.7f),
            radius = radius + 2.dp.toPx(),
            center = center,
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
        if (!isMicMuted) {
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 2.dp.toPx(),
                center = dotOffset
            )
        }

        // Core orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f), outerColor, innerColor),
                center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
                radius = radius * 1.4f
            ),
            radius = radius,
            center = center
        )
    }
}

@Composable
private fun CompactAudioBars(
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
    val activeLevel = when {
        isMicMuted -> 0f
        isSpeaking -> speakerLevel
        assistantState == AssistantState.LISTENING -> micLevel
        assistantState == AssistantState.CONNECTING -> 0.3f
        else -> 0.05f
    }
    val smooth by animateFloatAsState(
        targetValue = activeLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.7f),
        label = "compact_bars_level"
    )
    val barColor = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        isMicMuted -> TextMuted.copy(alpha = 0.45f)
        isSpeaking -> LavenderGlow
        assistantState == AssistantState.LISTENING -> CyanGlow
        else -> ElectricViolet
    }

    Canvas(modifier = modifier) {
        val count = 7
        val barWidth = 3.dp.toPx()
        val gap = ((size.width - count * barWidth) / (count - 1)).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val mid = (count - 1) / 2f

        for (i in 0 until count) {
            val env = (1f - (abs(i - mid) / mid) * 0.55f).coerceIn(0.35f, 1f)
            val wave = (sin(phase * 7f + i * 0.9f + PI.toFloat() * 0.2f) * 0.5f + 0.5f)
            val frac = if (isMicMuted) 0.22f else (0.28f + smooth * 0.85f) * (0.4f + wave * 0.6f)
            val h = (size.height * frac * env).coerceIn(barWidth, size.height)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
