package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ArushiViewModel
import com.example.R
import com.example.actions.DeviceActionResult
import com.example.audio.VoiceGateMode
import com.example.audio.VoiceGateSnapshot
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.media.ArushiAttachment
import com.example.media.AttachmentKind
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

    val hasCredentials = savedApiKey.isNotBlank() || viewModel.hasFirebaseConfig
    val needsApiKeyCard = isApiKeyLoaded && !hasCredentials
    val hasSavedHistory = conversationHistory.isNotEmpty() || memoryFacts.isNotEmpty()
    var voiceBannerDismissed by remember { mutableStateOf(false) }
    val showVoiceSetupBanner = voiceProfile == null &&
        hasCredentials &&
        hasMicPermission &&
        !voiceBannerDismissed &&
        assistantState == AssistantState.IDLE

    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showShareMediaSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showVoiceIdSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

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
        val permanentlyDenied = !granted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.RECORD_AUDIO
            )
        viewModel.onMicPermissionResult(
            granted = granted,
            permanentlyDenied = permanentlyDenied
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permanentlyDenied = !granted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA
            )
        viewModel.onCameraPermissionResult(
            granted = granted,
            permanentlyDenied = permanentlyDenied
        )
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCallPermissionResult(granted)
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onSmsPermissionResult(granted)
    }

    // Zero-permission Android Photo Picker for screenshots, photos & images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onMediaUriSelected(uri)
        }
    }

    // Zero-permission Storage Access Framework picker for PDF documents
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onMediaUriSelected(uri)
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openAccessibilitySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val requestMicPermissionOrSettings: () -> Unit = {
        if (micPermissionPermanentlyDenied) {
            openAppSettings()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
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
            if (cameraPermissionPermanentlyDenied) {
                openAppSettings()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        } else {
            viewModel.toggleCamera()
        }
    }

    val onExplainAttachmentClick: () -> Unit = {
        if (!hasCredentials) {
            viewModel.openApiKeyDialog()
        } else if (!hasMicPermission && (assistantState == AssistantState.IDLE || assistantState == AssistantState.ERROR)) {
            viewModel.explainCurrentAttachment()
            requestMicPermissionOrSettings()
        } else {
            viewModel.explainCurrentAttachment()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDeep,
                        Color(0xFF0E081F),
                        Color(0xFF150A2E),
                        ObsidianDeep
                    )
                )
            )
    ) {
        StudioBackdropGlow(assistantState = assistantState, emotion = emotion)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp)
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
                            .weight(1.05f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        StudioTopBar(
                            assistantState = assistantState,
                            hasApiKey = savedApiKey.isNotBlank(),
                            hasSavedHistory = hasSavedHistory,
                            hasVoiceProfile = voiceProfile != null,
                            hasVoiceLock = voiceProfile?.enabled == true,
                            onOpenVoiceId = { showVoiceIdSheet = true },
                            onOpenHistory = { showHistorySheet = true },
                            onOpenApiKey = { viewModel.openApiKeyDialog() },
                            onOpenDiagnostics = { showDiagnosticsSheet = true }
                        )
                        HeroLivePortraitStage(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            isCameraActive = isCameraActive,
                            isFrontCamera = isFrontCamera,
                            onFrameCaptured = { viewModel.onLiveCameraFrame(it) },
                            onFlipCamera = { viewModel.flipCamera() },
                            onCloseCamera = { viewModel.stopCamera() },
                            onSelectEmotion = { viewModel.setEmotionPreview(it) },
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = 370.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        StudioIntelligencePanel(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            transcript = transcript,
                            attachment = currentAttachment,
                            isProcessingAttachment = isProcessingAttachment,
                            savedUserName = savedUserName,
                            lastLeftOff = lastLeftOff,
                            isCameraActive = isCameraActive,
                            voiceGateState = voiceGateState,
                            onExplainAttachment = onExplainAttachmentClick,
                            onClearAttachment = { viewModel.clearCurrentAttachment() }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        StudioAlertStrip(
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
                        Spacer(modifier = Modifier.height(12.dp))
                        QuickPromptsCarousel(
                            hasAttachment = currentAttachment != null,
                            onHintClick = { prompt ->
                                if (!hasCredentials) {
                                    viewModel.openApiKeyDialog()
                                } else if (!hasMicPermission) {
                                    requestMicPermissionOrSettings()
                                } else if (prompt == "__EXPLAIN_ATTACHMENT__") {
                                    viewModel.explainCurrentAttachment()
                                } else {
                                    viewModel.triggerVoiceHint(prompt)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        StudioControlDock(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            hasMicPermission = hasMicPermission,
                            isCameraActive = isCameraActive,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            onUploadClick = { showShareMediaSheet = true },
                            onCameraClick = onCameraButtonClick,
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
                    StudioTopBar(
                        assistantState = assistantState,
                        hasApiKey = savedApiKey.isNotBlank(),
                        hasSavedHistory = hasSavedHistory,
                        hasVoiceProfile = voiceProfile != null,
                        hasVoiceLock = voiceProfile?.enabled == true,
                        onOpenVoiceId = { showVoiceIdSheet = true },
                        onOpenHistory = { showHistorySheet = true },
                        onOpenApiKey = { viewModel.openApiKeyDialog() },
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
                        HeroLivePortraitStage(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            isCameraActive = isCameraActive,
                            isFrontCamera = isFrontCamera,
                            onFrameCaptured = { viewModel.onLiveCameraFrame(it) },
                            onFlipCamera = { viewModel.flipCamera() },
                            onCloseCamera = { viewModel.stopCamera() },
                            onSelectEmotion = { viewModel.setEmotionPreview(it) },
                            modifier = Modifier.widthIn(
                                max = if (this@BoxWithConstraints.maxHeight < 710.dp) 256.dp else 318.dp
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        StudioIntelligencePanel(
                            assistantState = assistantState,
                            hasCredentials = hasCredentials,
                            transcript = transcript,
                            attachment = currentAttachment,
                            isProcessingAttachment = isProcessingAttachment,
                            savedUserName = savedUserName,
                            lastLeftOff = lastLeftOff,
                            isCameraActive = isCameraActive,
                            voiceGateState = voiceGateState,
                            onExplainAttachment = onExplainAttachmentClick,
                            onClearAttachment = { viewModel.clearCurrentAttachment() }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        StudioAlertStrip(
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

                        Spacer(modifier = Modifier.height(10.dp))

                        QuickPromptsCarousel(
                            hasAttachment = currentAttachment != null,
                            onHintClick = { prompt ->
                                if (!hasCredentials) {
                                    viewModel.openApiKeyDialog()
                                } else if (!hasMicPermission) {
                                    requestMicPermissionOrSettings()
                                } else if (prompt == "__EXPLAIN_ATTACHMENT__") {
                                    viewModel.explainCurrentAttachment()
                                } else {
                                    viewModel.triggerVoiceHint(prompt)
                                }
                            }
                        )
                    }

                    StudioControlDock(
                        assistantState = assistantState,
                        hasCredentials = hasCredentials,
                        hasMicPermission = hasMicPermission,
                        isCameraActive = isCameraActive,
                        micLevel = micLevel,
                        speakerLevel = speakerLevel,
                        onUploadClick = { showShareMediaSheet = true },
                        onCameraClick = onCameraButtonClick,
                        onMicClick = onPrimaryMicClick,
                        onTestSpeakerClick = { viewModel.testSpeaker440Hz() }
                    )
                }
            }
        }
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
                    if (!hasCredentials) {
                        viewModel.openApiKeyDialog()
                    } else if (!hasMicPermission) {
                        requestMicPermissionOrSettings()
                    } else {
                        viewModel.continueFromLastSession()
                    }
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
private fun StudioBackdropGlow(
    assistantState: AssistantState,
    emotion: ArushiEmotion
) {
    val accent = when {
        assistantState == AssistantState.ERROR -> CrimsonError
        emotion == ArushiEmotion.ANGRY -> Color(0xFFFF3B5C)
        emotion == ArushiEmotion.SHY -> RoseGlow
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.SPEAKING -> NeonMagenta
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> ElectricViolet
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.24f),
                    ElectricViolet.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.30f),
                radius = size.maxDimension * 0.55f
            ),
            center = Offset(size.width * 0.5f, size.height * 0.30f),
            radius = size.maxDimension * 0.55f
        )
    }
}

@Composable
private fun StudioTopBar(
    assistantState: AssistantState,
    hasApiKey: Boolean,
    hasSavedHistory: Boolean,
    hasVoiceProfile: Boolean,
    hasVoiceLock: Boolean,
    onOpenVoiceId: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenApiKey: () -> Unit,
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(ElectricViolet, NeonMagenta)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(13.dp)),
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
                LiveStatusIndicator(assistantState = assistantState)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(
                    onClick = onOpenVoiceId,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_id_button")
                        .clip(CircleShape)
                        .background(
                            when {
                                hasVoiceLock -> EmeraldOnline.copy(alpha = 0.16f)
                                hasVoiceProfile -> ElectricViolet.copy(alpha = 0.16f)
                                else -> ObsidianCard.copy(alpha = 0.78f)
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                hasVoiceLock -> EmeraldOnline.copy(alpha = 0.58f)
                                hasVoiceProfile -> ElectricViolet.copy(alpha = 0.45f)
                                else -> ObsidianCardBorder
                            },
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = stringResource(R.string.open_voice_id_desc),
                        tint = when {
                            hasVoiceLock -> EmeraldOnline
                            hasVoiceProfile -> LavenderGlow
                            else -> TextSecondary
                        }
                    )
                }
                if (!hasVoiceProfile) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .align(Alignment.TopEnd)
                            .padding(1.dp)
                            .clip(CircleShape)
                            .background(AmberConnecting)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("history_button")
                        .clip(CircleShape)
                        .background(
                            if (hasSavedHistory) ElectricViolet.copy(alpha = 0.20f) else ObsidianCard.copy(alpha = 0.78f)
                        )
                        .border(
                            1.dp,
                            if (hasSavedHistory) ElectricViolet.copy(alpha = 0.55f) else ObsidianCardBorder,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.open_history_desc),
                        tint = if (hasSavedHistory) LavenderGlow else TextSecondary
                    )
                }
                if (hasSavedHistory) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .align(Alignment.TopEnd)
                            .padding(1.dp)
                            .clip(CircleShape)
                            .background(EmeraldOnline)
                    )
                }
            }

            IconButton(
                onClick = onOpenApiKey,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("api_key_button")
                    .clip(CircleShape)
                    .background(
                        if (hasApiKey) EmeraldOnline.copy(alpha = 0.14f) else AmberConnecting.copy(alpha = 0.16f)
                    )
                    .border(
                        1.dp,
                        if (hasApiKey) EmeraldOnline.copy(alpha = 0.48f) else AmberConnecting.copy(alpha = 0.6f),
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
                onClick = onOpenDiagnostics,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pipeline_logs_button")
                    .clip(CircleShape)
                    .background(ObsidianCard.copy(alpha = 0.78f))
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
private fun LiveStatusIndicator(assistantState: AssistantState) {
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
            animation = tween(720, easing = FastOutSlowInEasing),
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
                .size(7.dp)
                .clip(CircleShape)
                .background(if (assistantState == AssistantState.IDLE) dotColor else dotColor.copy(alpha = alpha))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun HeroLivePortraitStage(
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    isCameraActive: Boolean,
    isFrontCamera: Boolean,
    onFrameCaptured: (ByteArray) -> Unit,
    onFlipCamera: () -> Unit,
    onCloseCamera: () -> Unit,
    onSelectEmotion: (ArushiEmotion) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            if (isCameraActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.92f)
                ) {
                    ArushiLiveCameraPreview(
                        isFrontCamera = isFrontCamera,
                        onFrameCaptured = onFrameCaptured,
                        onFlipCamera = onFlipCamera,
                        onCloseCamera = onCloseCamera,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Compact PiP live animated portrait so Arushi stays visible while watching live camera
                    Surface(
                        color = ObsidianDeep.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.5.dp,
                            when (assistantState) {
                                AssistantState.SPEAKING -> NeonMagenta
                                AssistantState.LISTENING -> EmeraldOnline
                                else -> ElectricViolet.copy(alpha = 0.8f)
                            }
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(104.dp)
                    ) {
                        ArushiLivePortrait(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                ArushiLivePortrait(
                    assistantState = assistantState,
                    emotion = emotion,
                    micLevel = micLevel,
                    speakerLevel = speakerLevel,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Frosted mood pill + live state overlay tucked neatly into bottom frame
            Surface(
                color = ObsidianDeep.copy(alpha = 0.74f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    when (emotion) {
                        ArushiEmotion.ANGRY -> CrimsonError.copy(alpha = 0.65f)
                        ArushiEmotion.SHY -> RoseGlow.copy(alpha = 0.65f)
                        else -> Color.White.copy(alpha = 0.14f)
                    }
                ),
                modifier = Modifier
                    .align(if (isCameraActive) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(
                        start = if (isCameraActive) 12.dp else 0.dp,
                        bottom = 10.dp
                    )
            ) {
                Text(
                    text = when (emotion) {
                        ArushiEmotion.SHY -> "Blushing • Shy"
                        ArushiEmotion.ANGRY -> "Annoyed • Angry"
                        ArushiEmotion.HAPPY -> "Playful • Happy"
                        ArushiEmotion.TEASING -> "Sassy • Teasing"
                        ArushiEmotion.NORMAL -> if (isCameraActive) {
                            "Seeing Camera Live"
                        } else if (assistantState == AssistantState.SPEAKING) {
                            "Speaking Live"
                        } else {
                            "Live Presence"
                        }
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

        ArushiAudioWaveform(
            assistantState = assistantState,
            emotion = emotion,
            micLevel = micLevel,
            speakerLevel = speakerLevel,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        // Unified frosted segmented mood selector
        Surface(
            color = ObsidianCard.copy(alpha = 0.68f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, ObsidianCardBorder)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    ArushiEmotion.NORMAL to "Natural",
                    ArushiEmotion.SHY to "Shy",
                    ArushiEmotion.ANGRY to "Angry"
                ).forEach { (mood, label) ->
                    val selected = emotion == mood ||
                        (mood == ArushiEmotion.NORMAL && (emotion == ArushiEmotion.HAPPY || emotion == ArushiEmotion.TEASING))
                    val accent = when (mood) {
                        ArushiEmotion.ANGRY -> CrimsonError
                        ArushiEmotion.SHY -> NeonMagenta
                        else -> ElectricViolet
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accent.copy(alpha = 0.28f) else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) accent.copy(alpha = 0.75f) else Color.Transparent,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { onSelectEmotion(mood) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("emotion_chip_${mood.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioIntelligencePanel(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    transcript: LiveTranscriptSnapshot,
    attachment: ArushiAttachment?,
    isProcessingAttachment: Boolean,
    savedUserName: String?,
    lastLeftOff: String?,
    isCameraActive: Boolean,
    voiceGateState: VoiceGateSnapshot,
    onExplainAttachment: () -> Unit,
    onClearAttachment: () -> Unit
) {
    Surface(
        color = ObsidianCard.copy(alpha = 0.72f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (voiceGateState.lockEnabled &&
                (assistantState == AssistantState.LISTENING || assistantState == AssistantState.SPEAKING || assistantState == AssistantState.CONNECTING)
            ) {
                val (badgeColor, badgeIcon, badgeText) = when (voiceGateState.mode) {
                    VoiceGateMode.AWAITING_CONFIRMATION -> Triple(
                        AmberConnecting,
                        Icons.Rounded.Lock,
                        "Voice Confirmation Needed — Speak first to unlock"
                    )
                    VoiceGateMode.BLOCKED_OTHER_SPEAKER -> Triple(
                        CrimsonError,
                        Icons.Rounded.VerifiedUser,
                        "Other voice ignored (${voiceGateState.blockedSpeechBursts}) • Listening only for you"
                    )
                    VoiceGateMode.OWNER_CONFIRMED -> Triple(
                        EmeraldOnline,
                        Icons.Rounded.VerifiedUser,
                        "Your Voice Confirmed (${(voiceGateState.lastScore * 100).toInt()}%) • Crowd Filtered"
                    )
                    VoiceGateMode.FILTERING_AMBIENT -> Triple(
                        EmeraldOnline,
                        Icons.Rounded.VerifiedUser,
                        "Crowd Shield Active • Listening only for your voice"
                    )
                    VoiceGateMode.UNPROTECTED -> Triple(LavenderGlow, Icons.Rounded.VerifiedUser, "")
                }
                if (badgeText.isNotEmpty()) {
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (isProcessingAttachment) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LavenderGlow
                    )
                    Text(
                        text = "Preparing your file for Arushi…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LavenderGlow
                    )
                }
            } else if (attachment != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianDeep)
                            .border(1.dp, ObsidianCardBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (attachment.previewBitmap != null) {
                            Image(
                                bitmap = attachment.previewBitmap,
                                contentDescription = attachment.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = if (attachment.kind == AttachmentKind.PDF) {
                                    Icons.Rounded.PictureAsPdf
                                } else {
                                    Icons.Rounded.Image
                                },
                                contentDescription = null,
                                tint = LavenderGlow
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (attachment.kind == AttachmentKind.PDF) {
                                    Icons.Rounded.Description
                                } else {
                                    Icons.Rounded.Image
                                },
                                contentDescription = null,
                                tint = LavenderGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (attachment.kind == AttachmentKind.PDF) {
                                    "PDF • ${attachment.analyzedPages}/${attachment.totalPages} page(s) ready"
                                } else {
                                    "Image ready for Arushi"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    TextButton(
                        onClick = onExplainAttachment,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.explain_attachment), color = LavenderGlow)
                    }

                    IconButton(
                        onClick = onClearAttachment,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.clear_attachment_desc),
                            tint = TextMuted
                        )
                    }
                }
            }

            val captionText = when {
                !hasCredentials ->
                    "Step 1: Add your Gemini API key below so Arushi can hear you, see camera/files, and reply in voice."
                assistantState == AssistantState.SPEAKING && transcript.arushiSaid.isNotBlank() ->
                    transcript.arushiSaid
                transcript.userHeard.isNotBlank() && assistantState == AssistantState.LISTENING ->
                    "\"${transcript.userHeard}\""
                voiceGateState.lockEnabled &&
                    voiceGateState.mode == VoiceGateMode.AWAITING_CONFIRMATION &&
                    assistantState == AssistantState.LISTENING ->
                    "Say a phrase first to confirm your voice — crowd & other voices stay blocked."
                isCameraActive && assistantState == AssistantState.LISTENING ->
                    "Live Camera active — show anything to Arushi and ask naturally…"
                assistantState == AssistantState.LISTENING ->
                    "Listening — talk naturally, open camera, or upload a photo/PDF…"
                assistantState == AssistantState.CONNECTING ->
                    "Connecting to Arushi on Gemini Live…"
                assistantState == AssistantState.SPEAKING ->
                    "Arushi is speaking…"
                !savedUserName.isNullOrBlank() && !lastLeftOff.isNullOrBlank() ->
                    "Welcome back, $savedUserName! Tap the mic or History to continue where we left off."
                !savedUserName.isNullOrBlank() ->
                    "Welcome back, $savedUserName! Arushi remembers our talks — tap mic or camera."
                !lastLeftOff.isNullOrBlank() ->
                    "Memory ready — tap the mic or History to continue right where we left off."
                else ->
                    "Tap the mic to talk, open live camera, or attach a photo, screenshot, or PDF."
            }

            Text(
                text = captionText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (assistantState == AssistantState.SPEAKING) RoseGlow else TextPrimary,
                textAlign = if (attachment == null && !isProcessingAttachment) TextAlign.Center else TextAlign.Start,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StudioAlertStrip(
    needsApiKeyCard: Boolean,
    hasMicPermission: Boolean,
    micPermissionPermanentlyDenied: Boolean,
    hasContactsPermission: Boolean,
    needsContactsPrompt: Boolean,
    hasCallPermission: Boolean,
    needsCallPrompt: Boolean,
    hasSmsPermission: Boolean,
    needsSmsPrompt: Boolean,
    isWhatsAppAutoSendEnabled: Boolean,
    needsWhatsAppAutoSendPrompt: Boolean,
    isBackgroundRestricted: Boolean,
    showVoiceSetupBanner: Boolean,
    errorMessage: String?,
    lastAction: DeviceActionResult?,
    onOpenVoiceId: () -> Unit,
    onDismissVoiceBanner: () -> Unit,
    onOpenApiKey: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestContacts: () -> Unit,
    onDismissContacts: () -> Unit,
    onRequestCall: () -> Unit,
    onDismissCall: () -> Unit,
    onRequestSms: () -> Unit,
    onDismissSms: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismissWhatsAppAutoSend: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(visible = showVoiceSetupBanner, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Rounded.VerifiedUser, contentDescription = null, tint = LavenderGlow)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.voice_id_setup_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissVoiceBanner) {
                        Text("Later", color = TextMuted)
                    }
                    Button(
                        onClick = onOpenVoiceId,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("setup_voice_id_banner_button")
                    ) {
                        Text(stringResource(R.string.voice_id_setup_cta))
                    }
                }
            }
        }
        AnimatedVisibility(visible = needsApiKeyCard, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.68f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Rounded.Key, contentDescription = null, tint = AmberConnecting)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.api_key_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenApiKey,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberConnecting, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_api_key_card_button")
                    ) {
                        Text("Enter Key")
                    }
                }
            }
        }

        AnimatedVisibility(visible = !hasMicPermission, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (micPermissionPermanentlyDenied) {
                            "Microphone is blocked in Android settings. Open Settings to enable it so Arushi can hear you."
                        } else {
                            stringResource(R.string.mic_permission_rationale)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = if (micPermissionPermanentlyDenied) onOpenAppSettings else onRequestMic,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_mic_button")
                    ) {
                        Text(if (micPermissionPermanentlyDenied) "Settings" else stringResource(R.string.grant_mic_permission))
                    }
                }
            }
        }

        AnimatedVisibility(visible = needsContactsPrompt && !hasContactsPermission, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Rounded.Contacts, contentDescription = null, tint = AmberConnecting)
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

        AnimatedVisibility(visible = needsCallPrompt && !hasCallPermission, enter = fadeIn(), exit = fadeOut()) {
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
                    Icon(imageVector = Icons.Rounded.Call, contentDescription = null, tint = AmberConnecting)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.call_permission_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissCall) {
                        Text("Dialer", color = TextMuted)
                    }
                    Button(
                        onClick = onRequestCall,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberConnecting, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_call_button")
                    ) {
                        Text(stringResource(R.string.grant_call_permission))
                    }
                }
            }
        }

        AnimatedVisibility(visible = needsSmsPrompt && !hasSmsPermission, enter = fadeIn(), exit = fadeOut()) {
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
                    Icon(imageVector = Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = AmberConnecting)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sms_permission_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissSms) {
                        Text("Open App", color = TextMuted)
                    }
                    Button(
                        onClick = onRequestSms,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberConnecting, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_sms_button")
                    ) {
                        Text(stringResource(R.string.grant_sms_permission))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = needsWhatsAppAutoSendPrompt && !isWhatsAppAutoSendEnabled,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, tint = LavenderGlow)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.whatsapp_autosend_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissWhatsAppAutoSend) {
                        Text("Later", color = TextMuted)
                    }
                    Button(
                        onClick = onOpenAccessibility,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("enable_whatsapp_autosend_button")
                    ) {
                        Text(stringResource(R.string.enable_whatsapp_autosend_btn))
                    }
                }
            }
        }

        AnimatedVisibility(visible = isBackgroundRestricted, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Rounded.ErrorOutline, contentDescription = null, tint = AmberConnecting)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.background_restricted_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenAppSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberConnecting, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("fix_background_button")
                    ) {
                        Text(stringResource(R.string.fix_background_button))
                    }
                }
            }
        }

        AnimatedVisibility(visible = lastAction != null, enter = fadeIn(), exit = fadeOut()) {
            lastAction?.let { action ->
                val accent = if (action.success) EmeraldOnline else AmberConnecting
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                action.toolName.contains("Call", ignoreCase = true) -> Icons.Rounded.Call
                                action.toolName.contains("Message", ignoreCase = true) -> Icons.Rounded.ChatBubbleOutline
                                else -> Icons.Rounded.AutoAwesome
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${action.toolName}: ${action.summary}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = CrimsonError.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.48f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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

@Composable
private fun QuickPromptsCarousel(
    hasAttachment: Boolean,
    onHintClick: (String) -> Unit
) {
    val hints = buildList {
        if (hasAttachment) {
            add("Explain what this is" to "__EXPLAIN_ATTACHMENT__")
        }
        add(stringResource(R.string.hint_whatsapp_msg) to "Mom ko WhatsApp pe message likho ki main ghar pahunch kar call karunga")
        add(stringResource(R.string.hint_shy) to "Tum bahut cute ho")
        add(stringResource(R.string.hint_angry) to "Mujhse gussa ho?")
        add(stringResource(R.string.hint_whatsapp) to "WhatsApp kholo")
        add(stringResource(R.string.hint_call_mom) to "Call Mom")
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        items(hints) { (label, prompt) ->
            Surface(
                color = ObsidianCard.copy(alpha = 0.65f),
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
private fun StudioControlDock(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    hasMicPermission: Boolean,
    isCameraActive: Boolean,
    micLevel: Float,
    speakerLevel: Float,
    onUploadClick: () -> Unit,
    onCameraClick: () -> Unit,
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

    val activePulse = if (assistantState == AssistantState.SPEAKING) speakerLevel else micLevel

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Upload Screenshot / Photo / Image / PDF
            IconButton(
                onClick = onUploadClick,
                modifier = Modifier
                    .size(50.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .border(1.dp, ObsidianCardBorder, CircleShape)
                    .testTag("upload_media_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = stringResource(R.string.upload_media_desc),
                    tint = LavenderGlow,
                    modifier = Modifier.size(22.dp)
                )
            }

            // 2. Live Camera Vision toggle
            IconButton(
                onClick = onCameraClick,
                modifier = Modifier
                    .size(50.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        if (isCameraActive) EmeraldOnline.copy(alpha = 0.20f) else ObsidianCard.copy(alpha = 0.85f)
                    )
                    .border(
                        1.dp,
                        if (isCameraActive) EmeraldOnline.copy(alpha = 0.72f) else ObsidianCardBorder,
                        CircleShape
                    )
                    .testTag("camera_toggle_button")
            ) {
                Icon(
                    imageVector = if (isCameraActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = stringResource(R.string.camera_button_desc),
                    tint = if (isCameraActive) EmeraldOnline else LavenderGlow,
                    modifier = Modifier.size(22.dp)
                )
            }

            // 3. Center: Primary Voice Orb
            Box(
                modifier = Modifier
                    .size(78.dp + (activePulse * 12f).dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        ambientColor = ElectricViolet,
                        spotColor = NeonMagenta
                    )
                    .clip(CircleShape)
                    .background(buttonBrush)
                    .border(2.dp, Color.White.copy(alpha = 0.28f), CircleShape)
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
                    modifier = Modifier.size(32.dp)
                )
            }

            // 4. Right: Speaker Diagnostic Test
            IconButton(
                onClick = onTestSpeakerClick,
                modifier = Modifier
                    .size(50.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .border(1.dp, ObsidianCardBorder, CircleShape)
                    .testTag("test_speaker_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.speaker_test_desc),
                    tint = LavenderGlow,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Text(
            text = when {
                !hasCredentials -> "Enter Gemini API key first to talk, open camera, or analyze files"
                !hasMicPermission -> "Tap orb to allow microphone & wake Arushi"
                isCameraActive -> "Live Camera active • Arushi sees what you show in real time"
                isLive -> "Live voice active • Open Camera, attach Photo/PDF, or speak anytime"
                else -> "Tap orb to talk • Open Camera or attach Photo/PDF on left"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
