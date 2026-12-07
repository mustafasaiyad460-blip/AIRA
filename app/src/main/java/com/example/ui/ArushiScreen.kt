package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ApiKeyRepository
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ArushiViewModel
import com.example.R
import com.example.actions.DeviceActionResult
import com.example.audio.PipelineLogEntry
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArushiScreen(viewModel: ArushiViewModel) {
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val emotion by viewModel.emotion.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val transcript by viewModel.transcript.collectAsStateWithLifecycle()
    val lastAction by viewModel.lastAction.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val speakerLevel by viewModel.speakerLevel.collectAsStateWithLifecycle()
    val hasMicPermission by viewModel.hasMicPermission.collectAsStateWithLifecycle()
    val micPermissionDenied by viewModel.micPermissionDenied.collectAsStateWithLifecycle()
    val hasContactsPermission by viewModel.hasContactsPermission.collectAsStateWithLifecycle()
    val needsContactsPrompt by viewModel.needsContactsPrompt.collectAsStateWithLifecycle()
    val logs by viewModel.pipelineLogs.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.savedApiKey.collectAsStateWithLifecycle()
    val isApiKeyLoaded by viewModel.isApiKeyLoaded.collectAsStateWithLifecycle()
    val showApiKeyDialog by viewModel.showApiKeyDialog.collectAsStateWithLifecycle()

    val hasCredentials = savedApiKey.isNotBlank() || viewModel.hasFirebaseConfig
    val needsApiKeyCard = isApiKeyLoaded && !hasCredentials

    var showDiagnosticsSheet by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    val context = LocalContext.current
    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val onPrimaryMicClick: () -> Unit = {
        if (!hasCredentials) {
            viewModel.openApiKeyDialog()
        } else if (!hasMicPermission && (assistantState == AssistantState.IDLE || assistantState == AssistantState.ERROR)) {
            if (micPermissionDenied) {
                openAppSettings()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            viewModel.toggleVoiceSession()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDeep,
                        ObsidianSurface,
                        Color(0xFF14092B),
                        ObsidianDeep
                    )
                )
            )
    ) {
        AmbientCosmicGlow(assistantState = assistantState)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            val isWideLayout = maxWidth >= 700.dp

            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        ArushiTopBar(
                            assistantState = assistantState,
                            hasApiKey = savedApiKey.isNotBlank(),
                            onOpenApiKey = { viewModel.openApiKeyDialog() },
                            onTestSpeaker = { viewModel.testSpeaker440Hz() },
                            onOpenDiagnostics = { showDiagnosticsSheet = true }
                        )
                        ArushiLivePortraitStage(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            onSelectEmotion = { viewModel.setEmotionPreview(it) },
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = 360.dp)
                        )
                        VoiceCaptionPill(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            transcript = transcript
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight()
                            .widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        StatusAndPermissionCards(
                            needsApiKeyCard = needsApiKeyCard,
                            hasMicPermission = hasMicPermission,
                            micPermissionDenied = micPermissionDenied,
                            hasContactsPermission = hasContactsPermission,
                            needsContactsPrompt = needsContactsPrompt,
                            errorMessage = errorMessage,
                            lastAction = lastAction,
                            onOpenApiKey = { viewModel.openApiKeyDialog() },
                            onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onOpenAppSettings = openAppSettings,
                            onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            onDismissContacts = { viewModel.dismissContactsPrompt() }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        VoiceHintsStrip(
                            onHintClick = { hint ->
                                if (!hasCredentials) {
                                    viewModel.openApiKeyDialog()
                                } else if (!hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.triggerVoiceHint(hint)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        PrimaryVoiceDock(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            hasMicPermission = hasMicPermission,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            onMicClick = onPrimaryMicClick,
                            onTestSpeakerClick = { viewModel.testSpeaker440Hz() }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    ArushiTopBar(
                        assistantState = assistantState,
                        hasApiKey = savedApiKey.isNotBlank(),
                        onOpenApiKey = { viewModel.openApiKeyDialog() },
                        onTestSpeaker = { viewModel.testSpeaker440Hz() },
                        onOpenDiagnostics = { showDiagnosticsSheet = true }
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ArushiLivePortraitStage(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            onSelectEmotion = { viewModel.setEmotionPreview(it) },
                            modifier = Modifier
                                .widthIn(
                                    max = if (this@BoxWithConstraints.maxHeight < 700.dp) 248.dp else 306.dp
                                )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        VoiceCaptionPill(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            transcript = transcript
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        StatusAndPermissionCards(
                            needsApiKeyCard = needsApiKeyCard,
                            hasMicPermission = hasMicPermission,
                            micPermissionDenied = micPermissionDenied,
                            hasContactsPermission = hasContactsPermission,
                            needsContactsPrompt = needsContactsPrompt,
                            errorMessage = errorMessage,
                            lastAction = lastAction,
                            onOpenApiKey = { viewModel.openApiKeyDialog() },
                            onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onOpenAppSettings = openAppSettings,
                            onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            onDismissContacts = { viewModel.dismissContactsPrompt() }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        VoiceHintsStrip(
                            onHintClick = { hint ->
                                if (!hasCredentials) {
                                    viewModel.openApiKeyDialog()
                                } else if (!hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.triggerVoiceHint(hint)
                                }
                            }
                        )
                    }

                    PrimaryVoiceDock(
                        assistantState = assistantState,
                        hasCredentials = hasCredentials,
                        hasMicPermission = hasMicPermission,
                        micLevel = micLevel,
                        speakerLevel = speakerLevel,
                        onMicClick = onPrimaryMicClick,
                        onTestSpeakerClick = { viewModel.testSpeaker440Hz() }
                    )
                }
            }
        }
    }

    if (showApiKeyDialog) {
        ApiKeySetupDialog(
            currentKey = savedApiKey,
            onDismiss = { viewModel.dismissApiKeyDialog() },
            onSaveAndConnect = { newKey ->
                viewModel.saveApiKey(newKey, connectAfterSave = true)
                if (!hasMicPermission) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onClearKey = { viewModel.clearApiKey() }
        )
    }

    if (showDiagnosticsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDiagnosticsSheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            PipelineDiagnosticsSheet(
                logs = logs,
                onTestSpeaker = { viewModel.testSpeaker440Hz() },
                onClear = { viewModel.clearLogs() },
                onClose = { showDiagnosticsSheet = false }
            )
        }
    }
}

@Composable
private fun AmbientCosmicGlow(assistantState: AssistantState) {
    val accent = when (assistantState) {
        AssistantState.IDLE -> ElectricViolet
        AssistantState.CONNECTING -> AmberConnecting
        AssistantState.LISTENING -> EmeraldOnline
        AssistantState.SPEAKING -> NeonMagenta
        AssistantState.ERROR -> CrimsonError
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.22f),
                    ElectricViolet.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.maxDimension * 0.52f
            ),
            center = Offset(size.width * 0.5f, size.height * 0.34f),
            radius = size.maxDimension * 0.52f
        )
    }
}

@Composable
private fun ArushiTopBar(
    assistantState: AssistantState,
    hasApiKey: Boolean,
    onOpenApiKey: () -> Unit,
    onTestSpeaker: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(listOf(ElectricViolet, NeonMagenta))
                    )
                    .border(1.dp, LavenderGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "A",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                StateStatusBadge(assistantState = assistantState)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenApiKey,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("api_key_button")
                    .clip(CircleShape)
                    .background(
                        if (hasApiKey) EmeraldOnline.copy(alpha = 0.16f) else AmberConnecting.copy(alpha = 0.18f)
                    )
                    .border(
                        1.dp,
                        if (hasApiKey) EmeraldOnline.copy(alpha = 0.55f) else AmberConnecting.copy(alpha = 0.65f),
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = stringResource(R.string.api_key_update_desc),
                    tint = if (hasApiKey) EmeraldOnline else AmberConnecting
                )
            }

            IconButton(
                onClick = onTestSpeaker,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("test_speaker_icon_button")
                    .clip(CircleShape)
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .border(1.dp, ObsidianCardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.speaker_test_desc),
                    tint = LavenderGlow
                )
            }

            IconButton(
                onClick = onOpenDiagnostics,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pipeline_logs_button")
                    .clip(CircleShape)
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .border(1.dp, ObsidianCardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = stringResource(R.string.open_diagnostics_desc),
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun StateStatusBadge(assistantState: AssistantState) {
    val (dotColor, label) = when (assistantState) {
        AssistantState.IDLE -> LavenderGlow to stringResource(R.string.state_idle)
        AssistantState.CONNECTING -> AmberConnecting to stringResource(R.string.state_connecting)
        AssistantState.LISTENING -> EmeraldOnline to stringResource(R.string.state_listening)
        AssistantState.SPEAKING -> NeonMagenta to stringResource(R.string.state_speaking)
        AssistantState.ERROR -> CrimsonError to stringResource(R.string.state_error)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "status_dot_alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (assistantState == AssistantState.IDLE) dotColor else dotColor.copy(alpha = alpha)
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun ArushiLivePortraitStage(
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    onSelectEmotion: (ArushiEmotion) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            ArushiLivePortrait(
                assistantState = assistantState,
                emotion = emotion,
                micLevel = micLevel,
                speakerLevel = speakerLevel,
                modifier = Modifier.fillMaxWidth()
            )

            // Floating mood status badge over bottom edge of studio viewport
            Surface(
                color = ObsidianDeep.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    when (emotion) {
                        ArushiEmotion.ANGRY -> CrimsonError.copy(alpha = 0.7f)
                        ArushiEmotion.SHY -> RoseGlow.copy(alpha = 0.7f)
                        else -> ObsidianCardBorder
                    }
                ),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Text(
                    text = when (emotion) {
                        ArushiEmotion.SHY -> "Blushing • Shy"
                        ArushiEmotion.ANGRY -> "Annoyed • Angry"
                        ArushiEmotion.HAPPY -> "Playful • Happy"
                        ArushiEmotion.TEASING -> "Sassy • Teasing"
                        ArushiEmotion.NORMAL -> if (assistantState == AssistantState.SPEAKING) "Speaking Live" else "Natural • Present"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = when (emotion) {
                        ArushiEmotion.ANGRY -> Color(0xFFFCA5A5)
                        ArushiEmotion.SHY -> RoseGlow
                        else -> LavenderGlow
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        // Quick mood switcher to preview Natural / Shy / Angry expressions anytime
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                ArushiEmotion.NORMAL to "Natural",
                ArushiEmotion.SHY to "Shy",
                ArushiEmotion.ANGRY to "Angry"
            ).forEach { (mood, label) ->
                val selected = emotion == mood || (mood == ArushiEmotion.NORMAL && (emotion == ArushiEmotion.HAPPY || emotion == ArushiEmotion.TEASING))
                val accent = when (mood) {
                    ArushiEmotion.ANGRY -> CrimsonError
                    ArushiEmotion.SHY -> NeonMagenta
                    else -> ElectricViolet
                }
                Surface(
                    color = if (selected) accent.copy(alpha = 0.24f) else ObsidianCard.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) accent else ObsidianCardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectEmotion(mood) }
                        .testTag("emotion_chip_${mood.name.lowercase()}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) TextPrimary else TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCaptionPill(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    transcript: LiveTranscriptSnapshot
) {
    val captionText = when {
        !hasCredentials ->
            "Step 1: Enter your Gemini API key below so Arushi can hear and speak with you."
        assistantState == AssistantState.SPEAKING && transcript.arushiSaid.isNotBlank() ->
            transcript.arushiSaid
        transcript.userHeard.isNotBlank() && assistantState == AssistantState.LISTENING ->
            "\"${transcript.userHeard}\""
        assistantState == AssistantState.LISTENING ->
            "Speak naturally in Hindi, Hinglish, English, or any language…"
        assistantState == AssistantState.CONNECTING ->
            "Waking Arushi up on Gemini Live…"
        assistantState == AssistantState.SPEAKING ->
            "Arushi is replying…"
        else ->
            "Tap the mic orb below and talk to Arushi."
    }

    Surface(
        color = ObsidianCard.copy(alpha = 0.78f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = captionText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (assistantState == AssistantState.SPEAKING) RoseGlow else TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun StatusAndPermissionCards(
    needsApiKeyCard: Boolean,
    hasMicPermission: Boolean,
    micPermissionDenied: Boolean,
    hasContactsPermission: Boolean,
    needsContactsPrompt: Boolean,
    errorMessage: String?,
    lastAction: DeviceActionResult?,
    onOpenApiKey: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestContacts: () -> Unit,
    onDismissContacts: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(
            visible = needsApiKeyCard,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = AmberConnecting
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.api_key_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = onOpenApiKey,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberConnecting,
                            contentColor = ObsidianDeep
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_api_key_card_button")
                    ) {
                        Text("Enter Key")
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !hasMicPermission,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (micPermissionDenied) {
                            "Microphone access was denied. Enable Microphone in App Settings so Arushi can hear you."
                        } else {
                            stringResource(R.string.mic_permission_rationale)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = if (micPermissionDenied) onOpenAppSettings else onRequestMic,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_mic_button")
                    ) {
                        Text(if (micPermissionDenied) "Settings" else stringResource(R.string.grant_mic_permission))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = needsContactsPrompt && !hasContactsPermission,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contacts,
                        contentDescription = null,
                        tint = AmberConnecting
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.contacts_permission_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissContacts) {
                        Text("Later", color = TextMuted)
                    }
                    Button(
                        onClick = onRequestContacts,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberConnecting, contentColor = ObsidianDeep),
                        modifier = Modifier.testTag("grant_contacts_button")
                    ) {
                        Text(stringResource(R.string.grant_contacts_permission))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = lastAction != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            lastAction?.let { action ->
                val accent = if (action.success) EmeraldOnline else AmberConnecting
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (action.toolName.contains("Call", ignoreCase = true)) {
                                Icons.Rounded.Call
                            } else {
                                Icons.Rounded.AutoAwesome
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${action.toolName}: ${action.summary}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !errorMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = CrimsonError.copy(alpha = 0.15f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CrimsonError,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFECACA),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenApiKey,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Edit Key", color = LavenderGlow)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceHintsStrip(
    onHintClick: (String) -> Unit
) {
    val hints = listOf(
        stringResource(R.string.hint_shy) to "Tum bahut cute ho",
        stringResource(R.string.hint_angry) to "Mujhse gussa ho?",
        stringResource(R.string.hint_whatsapp) to "WhatsApp kholo",
        stringResource(R.string.hint_call_mom) to "Call Mom"
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        hints.forEach { (label, prompt) ->
            Surface(
                color = ObsidianCard.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onHintClick(prompt) }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = LavenderGlow,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun PrimaryVoiceDock(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    hasMicPermission: Boolean,
    micLevel: Float,
    speakerLevel: Float,
    onMicClick: () -> Unit,
    onTestSpeakerClick: () -> Unit
) {
    val isLive = assistantState == AssistantState.CONNECTING ||
        assistantState == AssistantState.LISTENING ||
        assistantState == AssistantState.SPEAKING

    val buttonBrush = when (assistantState) {
        AssistantState.LISTENING -> Brush.linearGradient(listOf(EmeraldOnline, Color(0xFF059669)))
        AssistantState.SPEAKING -> Brush.linearGradient(listOf(NeonMagenta, ElectricViolet))
        AssistantState.CONNECTING -> Brush.linearGradient(listOf(AmberConnecting, Color(0xFFD97706)))
        AssistantState.ERROR -> Brush.linearGradient(listOf(CrimsonError, NeonViolet))
        AssistantState.IDLE -> Brush.linearGradient(listOf(ElectricViolet, NeonMagenta))
    }

    val icon = when (assistantState) {
        AssistantState.SPEAKING -> Icons.Rounded.GraphicEq
        AssistantState.LISTENING, AssistantState.CONNECTING -> Icons.Rounded.Stop
        AssistantState.IDLE, AssistantState.ERROR -> Icons.Rounded.Mic
    }

    val activePulse = (if (assistantState == AssistantState.SPEAKING) speakerLevel else micLevel)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            OutlinedButton(
                onClick = onTestSpeakerClick,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = ObsidianCard.copy(alpha = 0.75f),
                    contentColor = LavenderGlow
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("test_speaker_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.test_speaker_label))
            }

            Box(
                modifier = Modifier
                    .size(84.dp + (activePulse * 12f).dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = ElectricViolet,
                        spotColor = NeonMagenta
                    )
                    .clip(CircleShape)
                    .background(buttonBrush)
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable(onClick = onMicClick)
                    .minimumInteractiveComponentSize()
                    .testTag("mic_power_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (isLive) {
                        stringResource(R.string.mic_button_stop)
                    } else {
                        stringResource(R.string.mic_button_start)
                    },
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Text(
            text = when {
                !hasCredentials -> "Enter Gemini API key first to connect Arushi's voice"
                !hasMicPermission -> "Tap orb to grant microphone & wake Arushi"
                isLive -> "Live voice active — speak anytime or tap to stop"
                else -> "Tap orb to start voice conversation"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ApiKeySetupDialog(
    currentKey: String,
    onDismiss: () -> Unit,
    onSaveAndConnect: (String) -> Unit,
    onClearKey: () -> Unit
) {
    var inputKey by remember(currentKey) { mutableStateOf(currentKey) }
    var revealKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = AmberConnecting
            )
        },
        title = {
            Text(
                text = stringResource(R.string.api_key_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.api_key_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                if (currentKey.isNotBlank()) {
                    Text(
                        text = "Saved key: ${ApiKeyRepository.maskKey(currentKey)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldOnline
                    )
                }

                OutlinedTextField(
                    value = inputKey,
                    onValueChange = { inputKey = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.api_key_placeholder)) },
                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealKey = !revealKey }) {
                            Icon(
                                imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealKey) "Hide API key" else "Show API key",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricViolet,
                        unfocusedBorderColor = ObsidianCardBorder,
                        focusedLabelColor = LavenderGlow,
                        unfocusedLabelColor = TextMuted,
                        cursorColor = NeonMagenta
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndConnect(inputKey) },
                enabled = inputKey.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_api_key_button")
            ) {
                Text(stringResource(R.string.api_key_save_connect))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentKey.isNotBlank()) {
                    TextButton(
                        onClick = {
                            onClearKey()
                            inputKey = ""
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.api_key_clear), color = CrimsonError)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun PipelineDiagnosticsSheet(
    logs: List<PipelineLogEntry>,
    onTestSpeaker: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.diagnostics_label),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTestSpeaker) {
                    Text("440Hz Test", color = LavenderGlow)
                }
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.clear_logs), color = TextSecondary)
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_diagnostics_desc),
                        tint = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = ObsidianDeep,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) {
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap the Mic Orb or Test Speaker to trace live audio pipeline events.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(logs.asReversed()) { entry ->
                        Text(
                            text = "${entry.timestamp} [${entry.stage}] ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isError) Color(0xFFFCA5A5) else LavenderGlow
                        )
                    }
                }
            }
        }
    }
}
