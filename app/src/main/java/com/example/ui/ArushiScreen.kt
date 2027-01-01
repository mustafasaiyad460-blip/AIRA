package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.example.assistant.ArushiVoiceInteractionService
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ArushiViewModel
import com.example.audio.AudioOutputMode
import com.example.audio.VoiceGateMode
import com.example.audio.VoiceGateSnapshot
import com.example.data.CompanionCustomizationPrefs
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RoseGlow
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
    val audioRouteState by viewModel.audioRouteState.collectAsStateWithLifecycle()
    val hasMicPermission by viewModel.hasMicPermission.collectAsStateWithLifecycle()
    val micPermissionPermanentlyDenied by viewModel.micPermissionPermanentlyDenied.collectAsStateWithLifecycle()
    val hasContactsPermission by viewModel.hasContactsPermission.collectAsStateWithLifecycle()
    val needsContactsPrompt by viewModel.needsContactsPrompt.collectAsStateWithLifecycle()
    val hasCallPermission by viewModel.hasCallPermission.collectAsStateWithLifecycle()
    val needsCallPrompt by viewModel.needsCallPrompt.collectAsStateWithLifecycle()
    val hasSmsPermission by viewModel.hasSmsPermission.collectAsStateWithLifecycle()
    val needsSmsPrompt by viewModel.needsSmsPrompt.collectAsStateWithLifecycle()
    val isWhatsAppAutoSendEnabled by viewModel.isWhatsAppAutoSendEnabled.collectAsStateWithLifecycle()
    val needsWhatsAppAutoSendPrompt by viewModel.needsWhatsAppAutoSendPrompt.collectAsStateWithLifecycle()
    val isBackgroundRestricted by viewModel.isBackgroundRestricted.collectAsStateWithLifecycle()
    val logs by viewModel.pipelineLogs.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.savedApiKey.collectAsStateWithLifecycle()
    val isApiKeyLoaded by viewModel.isApiKeyLoaded.collectAsStateWithLifecycle()
    val showApiKeyDialog by viewModel.showApiKeyDialog.collectAsStateWithLifecycle()
    val currentAttachment by viewModel.currentAttachment.collectAsStateWithLifecycle()
    val isProcessingAttachment by viewModel.isProcessingAttachment.collectAsStateWithLifecycle()
    val isSendingText by viewModel.isSendingText.collectAsStateWithLifecycle()
    val conversationHistory by viewModel.conversationHistory.collectAsStateWithLifecycle()
    val memoryFacts by viewModel.memoryFacts.collectAsStateWithLifecycle()
    val savedUserName by viewModel.savedUserName.collectAsStateWithLifecycle()
    val lastLeftOff by viewModel.lastLeftOff.collectAsStateWithLifecycle()
    val isCameraActive by viewModel.isCameraActive.collectAsStateWithLifecycle()
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val hasCameraPermission by viewModel.hasCameraPermission.collectAsStateWithLifecycle()
    val cameraPermissionPermanentlyDenied by viewModel.cameraPermissionPermanentlyDenied.collectAsStateWithLifecycle()
    val voiceProfile by viewModel.voiceProfile.collectAsStateWithLifecycle()
    val voiceEnrollmentState by viewModel.voiceEnrollmentState.collectAsStateWithLifecycle()
    val voiceGateState by viewModel.voiceGateState.collectAsStateWithLifecycle()
    val customization by viewModel.customization.collectAsStateWithLifecycle()
    val lastLatencyMs by viewModel.lastLatencyMs.collectAsStateWithLifecycle()
    val wardrobeState by viewModel.wardrobeState.collectAsStateWithLifecycle()
    val isGeneratingAvatar by viewModel.isGeneratingAvatar.collectAsStateWithLifecycle()
    val avatarGenerationNotice by viewModel.avatarGenerationNotice.collectAsStateWithLifecycle()
    val pendingHandoff by viewModel.pendingHandoff.collectAsStateWithLifecycle()

    val hasCredentials = savedApiKey.isNotBlank() || viewModel.hasFirebaseConfig
    val needsApiKeyCard = isApiKeyLoaded && !hasCredentials
    val hasSavedHistory = conversationHistory.isNotEmpty() || memoryFacts.isNotEmpty()

    var selectedTab by remember { mutableStateOf(ArushiTab.HOME) }
    var messageInput by remember { mutableStateOf("") }
    var voiceBannerDismissed by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(pendingHandoff?.token) {
        val handoff = pendingHandoff ?: return@LaunchedEffect
        if (handoff.openChat) {
            selectedTab = ArushiTab.CHAT
        }
        if (!handoff.draftText.isNullOrBlank()) {
            messageInput = handoff.draftText
        }
        viewModel.consumePendingHandoff()
    }

    val showVoiceSetupBanner = voiceProfile == null &&
        hasCredentials &&
        hasMicPermission &&
        !voiceBannerDismissed &&
        assistantState == AssistantState.IDLE

    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showShareMediaSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showVoiceIdSheet by remember { mutableStateOf(false) }
    var showAvatarStudioSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != ArushiTab.HOME) {
        selectedTab = ArushiTab.HOME
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isDefaultAssistant by remember {
        mutableStateOf(ArushiVoiceInteractionService.isDefaultAssistant(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                isDefaultAssistant = ArushiVoiceInteractionService.isDefaultAssistant(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permanentlyDenied = !granted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        viewModel.onMicPermissionResult(granted = granted, permanentlyDenied = permanentlyDenied)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permanentlyDenied = !granted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        viewModel.onCameraPermissionResult(granted = granted, permanentlyDenied = permanentlyDenied)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onContactsPermissionResult(granted) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onCallPermissionResult(granted) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onSmsPermissionResult(granted) }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshAudioDevices(emitToastOnChange = false)
        if (granted) {
            viewModel.setAudioMode(AudioOutputMode.EARPHONE)
        }
    }

    val onSelectAudioMode: (AudioOutputMode) -> Unit = { mode ->
        if (mode == AudioOutputMode.EARPHONE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !viewModel.hasBluetoothConnectPermission()
        ) {
            viewModel.setAudioMode(mode)
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.setAudioMode(mode)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.onMediaUriSelected(uri) }

    val customAvatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.saveCustomAvatarUri(uri) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.onMediaUriSelected(uri) }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    val openAccessibilitySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openAssistantSettings: () -> Unit = {
        ArushiVoiceInteractionService.openAssistantSettings(context)
    }

    val requestMicPermissionOrSettings: () -> Unit = {
        if (micPermissionPermanentlyDenied) openAppSettings()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val onPrimaryMicClick: () -> Unit = {
        if (!hasCredentials) {
            viewModel.openApiKeyDialog()
        } else if (!hasMicPermission && (assistantState == AssistantState.IDLE || assistantState == AssistantState.ERROR)) {
            requestMicPermissionOrSettings()
        } else {
            viewModel.toggleVoiceSession()
        }
    }

    val onCameraButtonClick: () -> Unit = {
        if (!hasCredentials) {
            viewModel.openApiKeyDialog()
        } else if (!hasCameraPermission) {
            if (cameraPermissionPermanentlyDenied) openAppSettings()
            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            viewModel.toggleCamera()
        }
    }

    val onSendTypedMessage: () -> Unit = {
        val trimmed = messageInput.trim()
        if (trimmed.isNotEmpty() || currentAttachment != null) {
            if (!hasCredentials) {
                viewModel.openApiKeyDialog()
            } else {
                messageInput = ""
                viewModel.sendTextMessage(trimmed)
            }
        }
    }

    val onExplainAttachmentClick: () -> Unit = {
        if (!hasCredentials) {
            viewModel.openApiKeyDialog()
        } else {
            viewModel.explainCurrentAttachment()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianDeep, ObsidianSurface, ObsidianDeep)
                )
            )
    ) {
        ArushiBackdropGlow(assistantState = assistantState, emotion = emotion)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 14.dp)
                .padding(top = 8.dp)
        ) {
            val isWideLayout = maxWidth >= 700.dp

            val alertsBlock: @Composable () -> Unit = {
                ArushiAlertBannerStrip(
                    needsApiKeyCard = needsApiKeyCard,
                    hasMicPermission = hasMicPermission,
                    micPermissionPermanentlyDenied = micPermissionPermanentlyDenied,
                    hasContactsPermission = hasContactsPermission,
                    needsContactsPrompt = needsContactsPrompt,
                    hasCallPermission = hasCallPermission,
                    needsCallPrompt = needsCallPrompt,
                    hasSmsPermission = hasSmsPermission,
                    needsSmsPrompt = needsSmsPrompt,
                    isWhatsAppAutoSendEnabled = isWhatsAppAutoSendEnabled,
                    needsWhatsAppAutoSendPrompt = needsWhatsAppAutoSendPrompt,
                    isBackgroundRestricted = isBackgroundRestricted,
                    showVoiceSetupBanner = showVoiceSetupBanner,
                    errorMessage = errorMessage,
                    lastAction = lastAction,
                    onOpenVoiceId = { showVoiceIdSheet = true },
                    onDismissVoiceBanner = { voiceBannerDismissed = true },
                    onOpenApiKey = { viewModel.openApiKeyDialog() },
                    onRequestMic = requestMicPermissionOrSettings,
                    onOpenAppSettings = openAppSettings,
                    onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                    onDismissContacts = { viewModel.dismissContactsPrompt() },
                    onRequestCall = { callPermissionLauncher.launch(Manifest.permission.CALL_PHONE) },
                    onDismissCall = { viewModel.dismissCallPrompt() },
                    onRequestSms = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                    onDismissSms = { viewModel.dismissSmsPrompt() },
                    onOpenAccessibility = openAccessibilitySettings,
                    onDismissWhatsAppAutoSend = { viewModel.dismissWhatsAppAutoSendPrompt() }
                )
            }

            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ArushiLeftSidebar(
                        selectedTab = selectedTab,
                        assistantState = assistantState,
                        hasCredentials = hasCredentials,
                        onSelectTab = { selectedTab = it },
                        onOpenDiagnostics = { showDiagnosticsSheet = true }
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AudioModeSwitcherPill(
                            routeState = audioRouteState,
                            onSelectMode = onSelectAudioMode,
                            onSelectManualMic = { viewModel.selectManualMicrophone(it) },
                            onRefreshDevices = { viewModel.refreshAudioDevices(emitToastOnChange = true) }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (selectedTab) {
                                ArushiTab.HOME -> {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        ) {
                                            ArushiHeroStage(
                                                assistantState = assistantState,
                                                emotion = emotion,
                                                micLevel = micLevel,
                                                speakerLevel = speakerLevel,
                                                customization = customization,
                                                isGeneratingAvatar = isGeneratingAvatar,
                                                isCameraActive = isCameraActive,
                                                isFrontCamera = isFrontCamera,
                                                transcript = transcript,
                                                voiceGateState = voiceGateState,
                                                onFrameCaptured = { viewModel.onLiveCameraFrame(it) },
                                                onFlipCamera = { viewModel.flipCamera() },
                                                onCloseCamera = { viewModel.stopCamera() },
                                                onSelectEmotion = { viewModel.setEmotionPreview(it) },
                                                onOpenAvatarStudio = { showAvatarStudioSheet = true },
                                                onOpenVoiceId = { showVoiceIdSheet = true },
                                                onPortraitTap = { viewModel.interruptIfSpeakingOrStandby() },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .padding(10.dp)
                                            ) {
                                                alertsBlock()
                                            }
                                        }

                                        Column(
                                            modifier = Modifier
                                                .width(248.dp)
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ArushiQuickActionsPanel(
                                                onAskAnything = { selectedTab = ArushiTab.CHAT },
                                                onSetTask = { selectedTab = ArushiTab.TASKS },
                                                onExplainSomething = { showShareMediaSheet = true },
                                                onOpenCompanion = {
                                                    selectedTab = ArushiTab.COMPANION
                                                    if (!isCameraActive && hasCameraPermission) {
                                                        viewModel.toggleCamera()
                                                    }
                                                },
                                                onJustTalk = onPrimaryMicClick
                                            )
                                            ArushiPersonalityPanel()
                                        }
                                    }
                                }
                                else -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        alertsBlock()
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            ArushiSecondaryTabContent(
                                                tab = selectedTab,
                                                viewModel = viewModel,
                                                assistantState = assistantState,
                                                emotion = emotion,
                                                micLevel = micLevel,
                                                speakerLevel = speakerLevel,
                                                isCameraActive = isCameraActive,
                                                isFrontCamera = isFrontCamera,
                                                isGeneratingAvatar = isGeneratingAvatar,
                                                transcript = transcript,
                                                conversationHistory = conversationHistory,
                                                memoryFacts = memoryFacts,
                                                savedUserName = savedUserName,
                                                lastLeftOff = lastLeftOff,
                                                savedGeminiKey = savedApiKey,
                                                customization = customization,
                                                voiceProfile = voiceProfile,
                                                hasMicPermission = hasMicPermission,
                                                hasCameraPermission = hasCameraPermission,
                                                hasContactsPermission = hasContactsPermission,
                                                hasCallPermission = hasCallPermission,
                                                hasSmsPermission = hasSmsPermission,
                                                isWhatsAppAutoSendEnabled = isWhatsAppAutoSendEnabled,
                                                isBackgroundRestricted = isBackgroundRestricted,
                                                isDefaultAssistant = isDefaultAssistant,
                                                onOpenHistory = { showHistorySheet = true },
                                                onOpenAvatarStudio = { showAvatarStudioSheet = true },
                                                onOpenVoiceId = { showVoiceIdSheet = true },
                                                onOpenAssistantSettings = openAssistantSettings,
                                                onOpenDiagnostics = { showDiagnosticsSheet = true },
                                                onRequestMic = requestMicPermissionOrSettings,
                                                onToggleCamera = onCameraButtonClick,
                                                onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                                onRequestCall = { callPermissionLauncher.launch(Manifest.permission.CALL_PHONE) },
                                                onRequestSms = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                                                onOpenAccessibility = openAccessibilitySettings,
                                                onOpenAppSettings = openAppSettings
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ArushiCommandBar(
                            messageText = messageInput,
                            onMessageChange = { messageInput = it },
                            onSendMessage = onSendTypedMessage,
                            onAttachClick = { showShareMediaSheet = true },
                            onVoiceToggleClick = onPrimaryMicClick,
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            hasMicPermission = hasMicPermission,
                            isSendingText = isSendingText,
                            attachment = currentAttachment,
                            isProcessingAttachment = isProcessingAttachment,
                            onExplainAttachment = onExplainAttachmentClick,
                            onClearAttachment = { viewModel.clearCurrentAttachment() },
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                .padding(bottom = if (isImeVisible) 6.dp else 10.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArushiCompactTopBar(
                        selectedTab = selectedTab,
                        assistantState = assistantState,
                        hasCredentials = hasCredentials,
                        hasSavedHistory = hasSavedHistory,
                        onSelectTab = { selectedTab = it },
                        onOpenHistory = { showHistorySheet = true },
                        onOpenApiKey = { viewModel.openApiKeyDialog() }
                    )

                    AudioModeSwitcherPill(
                        routeState = audioRouteState,
                        onSelectMode = onSelectAudioMode,
                        onSelectManualMic = { viewModel.selectManualMicrophone(it) },
                        onRefreshDevices = { viewModel.refreshAudioDevices(emitToastOnChange = true) }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (selectedTab) {
                            ArushiTab.HOME -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ArushiHeroStage(
                                        assistantState = assistantState,
                                        emotion = emotion,
                                        micLevel = micLevel,
                                        speakerLevel = speakerLevel,
                                        customization = customization,
                                        isGeneratingAvatar = isGeneratingAvatar,
                                        isCameraActive = isCameraActive,
                                        isFrontCamera = isFrontCamera,
                                        transcript = transcript,
                                        voiceGateState = voiceGateState,
                                        onFrameCaptured = { viewModel.onLiveCameraFrame(it) },
                                        onFlipCamera = { viewModel.flipCamera() },
                                        onCloseCamera = { viewModel.stopCamera() },
                                        onSelectEmotion = { viewModel.setEmotionPreview(it) },
                                        onOpenAvatarStudio = { showAvatarStudioSheet = true },
                                        onOpenVoiceId = { showVoiceIdSheet = true },
                                        onPortraitTap = { viewModel.interruptIfSpeakingOrStandby() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.12f)
                                    )

                                    alertsBlock()

                                    ArushiQuickActionsPanel(
                                        onAskAnything = { selectedTab = ArushiTab.CHAT },
                                        onSetTask = { selectedTab = ArushiTab.TASKS },
                                        onExplainSomething = { showShareMediaSheet = true },
                                        onOpenCompanion = {
                                            selectedTab = ArushiTab.COMPANION
                                            if (!isCameraActive && hasCameraPermission) {
                                                viewModel.toggleCamera()
                                            }
                                        },
                                        onJustTalk = onPrimaryMicClick,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    ArushiPersonalityPanel(
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    alertsBlock()
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        ArushiSecondaryTabContent(
                                            tab = selectedTab,
                                            viewModel = viewModel,
                                            assistantState = assistantState,
                                            emotion = emotion,
                                            micLevel = micLevel,
                                            speakerLevel = speakerLevel,
                                            isCameraActive = isCameraActive,
                                            isFrontCamera = isFrontCamera,
                                            isGeneratingAvatar = isGeneratingAvatar,
                                            transcript = transcript,
                                            conversationHistory = conversationHistory,
                                            memoryFacts = memoryFacts,
                                            savedUserName = savedUserName,
                                            lastLeftOff = lastLeftOff,
                                            savedGeminiKey = savedApiKey,
                                            customization = customization,
                                            voiceProfile = voiceProfile,
                                            hasMicPermission = hasMicPermission,
                                            hasCameraPermission = hasCameraPermission,
                                            hasContactsPermission = hasContactsPermission,
                                            hasCallPermission = hasCallPermission,
                                            hasSmsPermission = hasSmsPermission,
                                            isWhatsAppAutoSendEnabled = isWhatsAppAutoSendEnabled,
                                            isBackgroundRestricted = isBackgroundRestricted,
                                            isDefaultAssistant = isDefaultAssistant,
                                            onOpenHistory = { showHistorySheet = true },
                                            onOpenAvatarStudio = { showAvatarStudioSheet = true },
                                            onOpenVoiceId = { showVoiceIdSheet = true },
                                            onOpenAssistantSettings = openAssistantSettings,
                                            onOpenDiagnostics = { showDiagnosticsSheet = true },
                                            onRequestMic = requestMicPermissionOrSettings,
                                            onToggleCamera = onCameraButtonClick,
                                            onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                            onRequestCall = { callPermissionLauncher.launch(Manifest.permission.CALL_PHONE) },
                                            onRequestSms = { smsPermissionLauncher.launch(Manifest.permission.SEND_SMS) },
                                            onOpenAccessibility = openAccessibilitySettings,
                                            onOpenAppSettings = openAppSettings
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ArushiCommandBar(
                        messageText = messageInput,
                        onMessageChange = { messageInput = it },
                        onSendMessage = onSendTypedMessage,
                        onAttachClick = { showShareMediaSheet = true },
                        onVoiceToggleClick = onPrimaryMicClick,
                        assistantState = assistantState,
                        hasCredentials = hasCredentials,
                        hasMicPermission = hasMicPermission,
                        isSendingText = isSendingText,
                        attachment = currentAttachment,
                        isProcessingAttachment = isProcessingAttachment,
                        onExplainAttachment = onExplainAttachmentClick,
                        onClearAttachment = { viewModel.clearCurrentAttachment() },
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            .padding(bottom = if (isImeVisible) 6.dp else 10.dp)
                    )
                }
            }
        }

        AudioRouteToastBanner(
            toastEvent = audioRouteState.toastEvent,
            onDismiss = { viewModel.dismissAudioToast(it) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        )
    }

    if (showShareMediaSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showShareMediaSheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            ShareWithArushiSheet(
                onPickImageOrScreenshot = {
                    showShareMediaSheet = false
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickPdfDocument = {
                    showShareMediaSheet = false
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                },
                onClose = { showShareMediaSheet = false }
            )
        }
    }

    if (showApiKeyDialog) {
        ApiKeySetupDialog(
            currentGeminiKey = savedApiKey,
            onDismiss = { viewModel.dismissApiKeyDialog() },
            onSaveKey = { geminiKey, connectAfter ->
                viewModel.saveApiKey(geminiKey, connectAfterSave = connectAfter)
                if (connectAfter && !hasMicPermission) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onClearGeminiKey = { viewModel.clearApiKey() }
        )
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            ArushiHistorySheet(
                messages = conversationHistory,
                facts = memoryFacts,
                lastLeftOff = lastLeftOff,
                onContinueFromLast = {
                    showHistorySheet = false
                    if (!hasCredentials) viewModel.openApiKeyDialog()
                    else if (!hasMicPermission) requestMicPermissionOrSettings()
                    else viewModel.continueFromLastSession()
                },
                onDeleteFact = { viewModel.deleteMemoryFact(it) },
                onClearAll = { viewModel.clearMemoryHistory() },
                onClose = { showHistorySheet = false }
            )
        }
    }

    if (showVoiceIdSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.stopVoiceIdCaptureOnly()
                showVoiceIdSheet = false
            },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            VoiceIdShieldSheet(
                voiceProfile = voiceProfile,
                enrollmentState = voiceEnrollmentState,
                hasMicPermission = hasMicPermission,
                micLevel = micLevel,
                onRequestMicPermission = requestMicPermissionOrSettings,
                onRecordSample = { viewModel.startVoiceEnrollmentRecording() },
                onToggleTestVoice = { viewModel.toggleLiveVoiceTest() },
                onSetLockEnabled = { viewModel.setVoiceLockEnabled(it) },
                onSetRequireConfirmation = { viewModel.setRequireStartConfirmation(it) },
                onSetStrictness = { viewModel.setVoiceLockStrictness(it) },
                onRestartEnrollment = { viewModel.restartVoiceEnrollment() },
                onDeleteProfile = { viewModel.deleteVoiceProfile() },
                onClose = {
                    viewModel.stopVoiceIdCaptureOnly()
                    showVoiceIdSheet = false
                }
            )
        }
    }

    if (showAvatarStudioSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAvatarStudioSheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = TextPrimary
        ) {
            AvatarStudioSheet(
                customization = customization,
                currentEmotion = emotion,
                wardrobeState = wardrobeState,
                isGeneratingAvatar = isGeneratingAvatar,
                avatarNotice = avatarGenerationNotice,
                onGenerateAvatarLook = { viewModel.generateAvatarFromPrompt(it) },
                onSelectWardrobeLook = { viewModel.selectWardrobeLook(it) },
                onDeleteWardrobeLook = { viewModel.deleteWardrobeLook(it) },
                onResetDefaultLook = { viewModel.selectDefaultAvatarLook() },
                onSelectBuiltInAvatar = { viewModel.selectBuiltInAvatar(it) },
                onPickCustomAvatarPhoto = {
                    customAvatarPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onSelectVoiceName = { viewModel.selectVoiceName(it) },
                onSelectEmotion = { viewModel.setEmotionPreview(it) },
                onToggleFaceAnimation = { viewModel.setFaceAnimationEnabled(it) },
                onClose = { showAvatarStudioSheet = false }
            )
        }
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
                lastLatencyMs = lastLatencyMs,
                onTestSpeaker = { viewModel.testSpeaker440Hz() },
                onClear = { viewModel.clearLogs() },
                onClose = { showDiagnosticsSheet = false }
            )
        }
    }
}

@Composable
private fun ArushiHeroStage(
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    customization: CompanionCustomizationPrefs,
    isGeneratingAvatar: Boolean = false,
    isCameraActive: Boolean,
    isFrontCamera: Boolean,
    transcript: LiveTranscriptSnapshot,
    voiceGateState: VoiceGateSnapshot,
    onFrameCaptured: (ByteArray) -> Unit,
    onFlipCamera: () -> Unit,
    onCloseCamera: () -> Unit,
    onSelectEmotion: (ArushiEmotion) -> Unit,
    onOpenAvatarStudio: () -> Unit,
    onOpenVoiceId: () -> Unit,
    onPortraitTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(ObsidianDeep)
    ) {
        if (isCameraActive) {
            ArushiLiveCameraPreview(
                isFrontCamera = isFrontCamera,
                onFrameCaptured = onFrameCaptured,
                onFlipCamera = onFlipCamera,
                onCloseCamera = onCloseCamera,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = ObsidianDeep.copy(alpha = 0.90f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, ElectricViolet),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(96.dp)
            ) {
                ArushiLivePortrait(
                    assistantState = assistantState,
                    emotion = emotion,
                    micLevel = micLevel,
                    speakerLevel = speakerLevel,
                    customization = customization,
                    edgeVignette = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            ArushiLivePortrait(
                assistantState = assistantState,
                emotion = emotion,
                micLevel = micLevel,
                speakerLevel = speakerLevel,
                customization = customization,
                isGeneratingAvatar = isGeneratingAvatar,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        enabled = assistantState == AssistantState.SPEAKING || assistantState == AssistantState.STANDBY,
                        onClick = onPortraitTap
                    )
                    .testTag("hero_avatar_tap_interrupt")
            )

            Surface(
                color = ObsidianDeep.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    when {
                        voiceGateState.mode == VoiceGateMode.BLOCKED_OTHER_SPEAKER -> CrimsonError.copy(alpha = 0.85f)
                        voiceGateState.lockEnabled -> EmeraldOnline.copy(alpha = 0.8f)
                        else -> AmberConnecting.copy(alpha = 0.8f)
                    }
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenVoiceId)
                    .testTag("hero_voice_lock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (voiceGateState.lockEnabled) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                        contentDescription = if (voiceGateState.lockEnabled) {
                            "Voice Lock enabled, tap to manage"
                        } else {
                            "Voice Lock off, tap to enable Only My Voice"
                        },
                        tint = when {
                            voiceGateState.mode == VoiceGateMode.BLOCKED_OTHER_SPEAKER -> CrimsonError
                            voiceGateState.lockEnabled -> EmeraldOnline
                            else -> AmberConnecting
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            !voiceGateState.lockEnabled -> "Voice Lock OFF"
                            voiceGateState.mode == VoiceGateMode.BLOCKED_OTHER_SPEAKER ->
                                "Blocked (${voiceGateState.blockedSpeechBursts})"
                            voiceGateState.mode == VoiceGateMode.AWAITING_CONFIRMATION -> "Confirm Voice"
                            else -> "My Voice ON"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            Surface(
                color = ObsidianDeep.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.78f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenAvatarStudio)
                    .testTag("hero_customize_avatar_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                        contentDescription = "Customize avatar & voice",
                        tint = LavenderGlow,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Avatars & Voice",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isCameraActive) {
                Surface(
                    color = ObsidianDeep.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ObsidianCardBorder.copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            ArushiEmotion.HAPPY to "Playful",
                            ArushiEmotion.NORMAL to "Natural",
                            ArushiEmotion.SHY to "Shy",
                            ArushiEmotion.ANGRY to "Angry"
                        ).forEach { (mood, label) ->
                            val selected = emotion == mood ||
                                (mood == ArushiEmotion.HAPPY && emotion == ArushiEmotion.TEASING)
                            Surface(
                                color = if (selected) ElectricViolet.copy(alpha = 0.30f) else Color.Transparent,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSelectEmotion(mood) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            val liveOverlayText = when {
                transcript.arushiSaid.isNotBlank() && assistantState == AssistantState.SPEAKING ->
                    transcript.arushiSaid
                transcript.userHeard.isNotBlank() && assistantState == AssistantState.LISTENING ->
                    "\"${transcript.userHeard}\""
                voiceGateState.lockEnabled && assistantState == AssistantState.LISTENING ->
                    when (voiceGateState.mode) {
                        VoiceGateMode.AWAITING_CONFIRMATION -> "Confirm your voice first to unlock commands"
                        VoiceGateMode.BLOCKED_OTHER_SPEAKER -> "Ignoring crowd voices (${voiceGateState.blockedSpeechBursts})"
                        VoiceGateMode.OWNER_CONFIRMED, VoiceGateMode.FILTERING_AMBIENT -> "Your Voice Confirmed • Listening"
                        VoiceGateMode.UNPROTECTED -> null
                    }
                else -> null
            }

            if (!liveOverlayText.isNullOrBlank()) {
                Surface(
                    color = ObsidianDeep.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.78f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (voiceGateState.lockEnabled) {
                            Icon(
                                imageVector = if (voiceGateState.mode == VoiceGateMode.AWAITING_CONFIRMATION) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.VerifiedUser
                                },
                                contentDescription = null,
                                tint = if (voiceGateState.mode == VoiceGateMode.BLOCKED_OTHER_SPEAKER) {
                                    CrimsonError
                                } else {
                                    LavenderGlow
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = liveOverlayText,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArushiSecondaryTabContent(
    tab: ArushiTab,
    viewModel: ArushiViewModel,
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    isCameraActive: Boolean,
    isFrontCamera: Boolean,
    isGeneratingAvatar: Boolean = false,
    transcript: LiveTranscriptSnapshot,
    conversationHistory: List<com.example.data.memory.ConversationMessageEntity>,
    memoryFacts: List<com.example.data.memory.MemoryFactEntity>,
    savedUserName: String?,
    lastLeftOff: String?,
    savedGeminiKey: String,
    customization: CompanionCustomizationPrefs,
    voiceProfile: com.example.audio.VoiceProfile?,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    hasContactsPermission: Boolean,
    hasCallPermission: Boolean,
    hasSmsPermission: Boolean,
    isWhatsAppAutoSendEnabled: Boolean,
    isBackgroundRestricted: Boolean,
    isDefaultAssistant: Boolean,
    onOpenHistory: () -> Unit,
    onOpenAvatarStudio: () -> Unit,
    onOpenVoiceId: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestCall: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    when (tab) {
        ArushiTab.HOME -> Unit
        ArushiTab.CHAT -> ArushiChatTabView(
            messages = conversationHistory,
            transcript = transcript,
            assistantState = assistantState,
            lastLeftOff = lastLeftOff,
            onContinueFromLast = { viewModel.continueFromLastSession() },
            onOpenHistorySheet = onOpenHistory
        )
        ArushiTab.TASKS -> ArushiTasksTabView(
            facts = memoryFacts,
            savedUserName = savedUserName,
            onAddTask = { viewModel.addTaskItem(it) },
            onDeleteFact = { viewModel.deleteMemoryFact(it) },
            onAskArushiToReview = {
                viewModel.sendTextMessage("Review my current tasks and saved memories clearly.")
            }
        )
        ArushiTab.COMPANION -> ArushiCompanionTabView(
            assistantState = assistantState,
            emotion = emotion,
            micLevel = micLevel,
            speakerLevel = speakerLevel,
            customization = customization,
            isCameraActive = isCameraActive,
            isFrontCamera = isFrontCamera,
            isGeneratingAvatar = isGeneratingAvatar,
            voiceProfile = voiceProfile,
            onToggleCamera = onToggleCamera,
            onFlipCamera = { viewModel.flipCamera() },
            onCloseCamera = { viewModel.stopCamera() },
            onFrameCaptured = { viewModel.onLiveCameraFrame(it) },
            onSelectEmotion = { viewModel.setEmotionPreview(it) },
            onOpenAvatarStudio = onOpenAvatarStudio,
            onOpenVoiceId = onOpenVoiceId,
            onExecuteHint = { viewModel.sendTextMessage(it) }
        )
        ArushiTab.SETTINGS -> ArushiSettingsTabView(
            savedGeminiKey = savedGeminiKey,
            customization = customization,
            voiceProfile = voiceProfile,
            hasMicPermission = hasMicPermission,
            hasCameraPermission = hasCameraPermission,
            hasContactsPermission = hasContactsPermission,
            hasCallPermission = hasCallPermission,
            hasSmsPermission = hasSmsPermission,
            isWhatsAppAutoSendEnabled = isWhatsAppAutoSendEnabled,
            isBackgroundRestricted = isBackgroundRestricted,
            isDefaultAssistant = isDefaultAssistant,
            onOpenApiConfig = { viewModel.openApiKeyDialog() },
            onOpenAvatarStudio = onOpenAvatarStudio,
            onOpenVoiceId = onOpenVoiceId,
            onOpenAssistantSettings = onOpenAssistantSettings,
            onRequestMic = onRequestMic,
            onRequestCamera = onToggleCamera,
            onRequestContacts = onRequestContacts,
            onRequestCall = onRequestCall,
            onRequestSms = onRequestSms,
            onOpenAccessibility = onOpenAccessibility,
            onOpenAppSettings = onOpenAppSettings,
            onTestSpeaker = { viewModel.testSpeaker440Hz() },
            onOpenLogs = onOpenDiagnostics
        )
        ArushiTab.ABOUT -> ArushiAboutTabView(
            onOpenApiConfig = { viewModel.openApiKeyDialog() }
        )
    }
}

@Composable
private fun ArushiBackdropGlow(
    assistantState: AssistantState,
    emotion: ArushiEmotion
) {
    val accent = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        emotion == ArushiEmotion.ANGRY -> RoseGlow
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.SPEAKING -> LavenderGlow
        assistantState == AssistantState.STANDBY -> AmberConnecting.copy(alpha = 0.72f)
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> ElectricViolet
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.16f),
                    NeonViolet.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.maxDimension * 0.58f
            ),
            center = Offset(size.width * 0.5f, size.height * 0.34f),
            radius = size.maxDimension * 0.58f
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
