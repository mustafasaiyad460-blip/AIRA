package com.example

import android.Manifest
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.AndroidDeviceActions
import com.example.actions.DeviceActionResult
import com.example.audio.ArushiAudioEngine
import com.example.audio.AudioOutputMode
import com.example.audio.AudioRouteState
import com.example.audio.FrameFeatures
import com.example.audio.PipelineLogEntry
import com.example.audio.PipelineLogger
import com.example.audio.VoiceGateSnapshot
import com.example.audio.VoiceLockStrictness
import com.example.audio.VoiceProfile
import com.example.audio.VoiceprintEngine
import com.example.data.ApiKeyRepository
import com.example.data.CompanionCustomizationPrefs
import com.example.data.VoiceProfileRepository
import com.example.data.memory.ArushiMemoryRepository
import com.example.data.memory.ConversationMessageEntity
import com.example.data.memory.MemoryFactEntity
import com.example.live.ArushiLiveManager
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.media.ArushiAttachment
import com.example.media.DocumentAttachmentProcessor
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceEnrollmentUiState(
    val currentStep: Int = 0,
    val totalSteps: Int = 3,
    val isRecordingStep: Boolean = false,
    val stepProgress: Float = 0f,
    val completedSteps: Int = 0,
    val isTestingVoice: Boolean = false,
    val liveTestMatched: Boolean? = null,
    val liveTestScore: Float = 0f,
    val statusMessage: String? = null
)

class ArushiViewModel(application: Application) : AndroidViewModel(application) {
    private val logger = PipelineLogger()
    private val audioEngine = ArushiAudioEngine(application, logger)
    private val apiKeyRepository = ApiKeyRepository(application)
    private val memoryRepository = ArushiMemoryRepository(application)
    private val voiceProfileRepository = VoiceProfileRepository(application)

    private val _needsContactsPrompt = MutableStateFlow(false)
    val needsContactsPrompt: StateFlow<Boolean> = _needsContactsPrompt.asStateFlow()

    private val _needsCallPrompt = MutableStateFlow(false)
    val needsCallPrompt: StateFlow<Boolean> = _needsCallPrompt.asStateFlow()

    private val _needsSmsPrompt = MutableStateFlow(false)
    val needsSmsPrompt: StateFlow<Boolean> = _needsSmsPrompt.asStateFlow()

    private val _needsWhatsAppAutoSendPrompt = MutableStateFlow(false)
    val needsWhatsAppAutoSendPrompt: StateFlow<Boolean> = _needsWhatsAppAutoSendPrompt.asStateFlow()

    private val deviceActions = AndroidDeviceActions(
        context = application,
        logger = logger,
        onRequestContactsPermission = {
            _needsContactsPrompt.value = true
        },
        onRequestCallPermission = {
            _needsCallPrompt.value = true
        },
        onRequestSmsPermission = {
            _needsSmsPrompt.value = true
        },
        onNeedsWhatsAppAutoSendSetup = {
            _needsWhatsAppAutoSendPrompt.value = true
        }
    )

    private val liveManager = ArushiLiveManager(
        context = application,
        audioEngine = audioEngine,
        deviceActions = deviceActions,
        apiKeyRepository = apiKeyRepository,
        memoryRepository = memoryRepository,
        voiceProfileRepository = voiceProfileRepository,
        logger = logger
    )

    val assistantState: StateFlow<AssistantState> = liveManager.assistantState
    val emotion: StateFlow<com.example.ui.ArushiEmotion> = liveManager.emotion
    val errorMessage: StateFlow<String?> = liveManager.errorMessage
    val transcript: StateFlow<LiveTranscriptSnapshot> = liveManager.transcript
    val lastAction: StateFlow<DeviceActionResult?> = liveManager.lastAction
    val voiceGateState: StateFlow<VoiceGateSnapshot> = liveManager.voiceGateState
    val lastLatencyMs: StateFlow<Long?> = liveManager.lastLatencyMs
    val isSendingText: StateFlow<Boolean> = liveManager.isSendingText
    val micLevel: StateFlow<Float> = audioEngine.micLevel
    val speakerLevel: StateFlow<Float> = audioEngine.speakerLevel
    val audioRouteState: StateFlow<AudioRouteState> = audioEngine.audioRouteState
    val pipelineLogs: StateFlow<List<PipelineLogEntry>> = logger.logs

    val customization: StateFlow<CompanionCustomizationPrefs> =
        apiKeyRepository.customizationFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CompanionCustomizationPrefs()
        )

    val voiceProfile: StateFlow<VoiceProfile?> =
        voiceProfileRepository.voiceProfileFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _voiceEnrollmentState = MutableStateFlow(VoiceEnrollmentUiState())
    val voiceEnrollmentState: StateFlow<VoiceEnrollmentUiState> = _voiceEnrollmentState.asStateFlow()

    private val enrollmentFrames = mutableListOf<FrameFeatures>()
    private var voiceCaptureTimeoutJob: kotlinx.coroutines.Job? = null

    val conversationHistory: StateFlow<List<ConversationMessageEntity>> =
        memoryRepository.recentMessagesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val memoryFacts: StateFlow<List<MemoryFactEntity>> =
        memoryRepository.allFactsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val savedUserName: StateFlow<String?> =
        memoryRepository.savedUserNameFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val lastLeftOff: StateFlow<String?> =
        memoryRepository.lastLeftOffFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _savedApiKey = MutableStateFlow("")
    val savedApiKey: StateFlow<String> = _savedApiKey.asStateFlow()

    private val _isApiKeyLoaded = MutableStateFlow(false)
    val isApiKeyLoaded: StateFlow<Boolean> = _isApiKeyLoaded.asStateFlow()

    private val _showApiKeyDialog = MutableStateFlow(false)
    val showApiKeyDialog: StateFlow<Boolean> = _showApiKeyDialog.asStateFlow()

    private val _currentAttachment = MutableStateFlow<ArushiAttachment?>(null)
    val currentAttachment: StateFlow<ArushiAttachment?> = _currentAttachment.asStateFlow()

    private val _isProcessingAttachment = MutableStateFlow(false)
    val isProcessingAttachment: StateFlow<Boolean> = _isProcessingAttachment.asStateFlow()

    private var pendingAttachmentToSend: ArushiAttachment? = null
    private var pendingPromptToSend: String? = null

    private val _isCameraActive = MutableStateFlow(false)
    val isCameraActive: StateFlow<Boolean> = _isCameraActive.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    val hasFirebaseConfig: Boolean = FirebaseApp.getApps(application).isNotEmpty()

    init {
        viewModelScope.launch {
            voiceProfileRepository.voiceProfileFlow.collect { profile ->
                liveManager.updateActiveVoiceProfile(profile)
            }
        }
        viewModelScope.launch {
            apiKeyRepository.apiKeyFlow.collect { key ->
                _savedApiKey.value = key
                _isApiKeyLoaded.value = true
            }
        }
        viewModelScope.launch {
            apiKeyRepository.customizationFlow.collect { prefs ->
                liveManager.updateCustomization(prefs, reconnectIfVoiceChanged = true)
            }
        }
        viewModelScope.launch {
            liveManager.requiresApiKey.collect { needed ->
                if (needed) {
                    _showApiKeyDialog.value = true
                }
            }
        }
        viewModelScope.launch {
            liveManager.assistantState.collect { state ->
                if (state == AssistantState.LISTENING) {
                    val pendingAttach = pendingAttachmentToSend
                    if (pendingAttach != null) {
                        pendingAttachmentToSend = null
                        liveManager.showAttachmentToArushi(pendingAttach)
                    }
                    val pendingPrompt = pendingPromptToSend
                    if (pendingPrompt != null) {
                        pendingPromptToSend = null
                        liveManager.sendQuickVoiceHintPrompt(pendingPrompt)
                    }
                }
            }
        }
    }

    fun openApiKeyDialog() {
        _showApiKeyDialog.value = true
    }

    fun dismissApiKeyDialog() {
        _showApiKeyDialog.value = false
    }

    fun saveApiKey(rawKey: String, connectAfterSave: Boolean = true) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            apiKeyRepository.saveApiKey(cleaned)
            _savedApiKey.value = cleaned
            _showApiKeyDialog.value = false
            liveManager.clearError()
            logger.log("API_KEY", "Saved Gemini API key (${ApiKeyRepository.maskKey(cleaned)})")
            if (connectAfterSave && _hasMicPermission.value) {
                liveManager.startSession()
            }
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            liveManager.stopSession()
            apiKeyRepository.clearApiKey()
            _savedApiKey.value = ""
            liveManager.clearError()
            logger.log("API_KEY", "Cleared saved Gemini API key")
        }
    }

    fun setAudioMode(mode: AudioOutputMode) {
        audioEngine.setAudioMode(mode)
    }

    fun selectManualMicrophone(deviceId: Int?) {
        audioEngine.selectManualMicrophone(deviceId)
    }

    fun dismissAudioToast(toastId: Long) {
        audioEngine.dismissAudioToast(toastId)
    }

    fun refreshAudioDevices(emitToastOnChange: Boolean = true) {
        audioEngine.refreshAudioDevices(emitToastOnChange = emitToastOnChange)
    }

    fun hasBluetoothConnectPermission(): Boolean = audioEngine.hasBluetoothConnectPermission()

    fun sendTextMessage(rawText: String) {
        val cleaned = rawText.trim()
        val attachment = _currentAttachment.value
        if (cleaned.isEmpty() && attachment == null) return
        if (_savedApiKey.value.isBlank() && !hasFirebaseConfig) {
            _showApiKeyDialog.value = true
            return
        }
        viewModelScope.launch {
            _currentAttachment.value = null
            liveManager.sendTypedChatMessage(cleaned, attachment)
        }
    }

    fun addTaskItem(taskText: String) {
        val cleaned = taskText.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            memoryRepository.saveMemoryFact(
                keyRaw = "task_${System.currentTimeMillis()}",
                categoryRaw = "task",
                valueRaw = cleaned
            )
            logger.log("TASKS", "Saved task: $cleaned")
        }
    }

    fun onMediaUriSelected(uri: Uri) {
        viewModelScope.launch {
            _isProcessingAttachment.value = true
            try {
                val attachment = DocumentAttachmentProcessor.processUri(getApplication(), uri)
                _currentAttachment.value = attachment
                logger.log(
                    "MEDIA",
                    "Prepared ${attachment.kind.name} '${attachment.displayName}' (${attachment.analyzedPages}/${attachment.totalPages} pages)"
                )

                val state = assistantState.value
                if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                    liveManager.showAttachmentToArushi(attachment)
                }
            } catch (e: Exception) {
                logger.log("MEDIA", "Failed reading uploaded file", isError = true, throwable = e)
            } finally {
                _isProcessingAttachment.value = false
            }
        }
    }

    fun explainCurrentAttachment() {
        val attachment = _currentAttachment.value ?: return
        val state = assistantState.value
        viewModelScope.launch {
            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                liveManager.showAttachmentToArushi(attachment)
            } else {
                _currentAttachment.value = null
                liveManager.sendTypedChatMessage(
                    text = "Analyze and explain everything inside '${attachment.displayName}'.",
                    attachment = attachment
                )
            }
        }
    }

    fun clearCurrentAttachment() {
        _currentAttachment.value = null
        pendingAttachmentToSend = null
    }

    fun setEmotionPreview(emotion: com.example.ui.ArushiEmotion) {
        liveManager.setEmotionManually(emotion, reactInVoiceIfLive = true)
    }

    fun selectBuiltInAvatar(avatarId: String) {
        viewModelScope.launch {
            apiKeyRepository.selectBuiltInAvatar(avatarId)
            logger.log("AVATAR", "Switched companion avatar -> $avatarId")
        }
    }

    fun saveCustomAvatarUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = apiKeyRepository.saveCustomAvatarFromUri(uri)
            if (savedPath != null) {
                logger.log("AVATAR", "Saved custom photo avatar")
            } else {
                logger.log("AVATAR", "Could not read selected custom avatar photo", isError = true)
            }
        }
    }

    fun selectVoiceName(voiceName: String) {
        viewModelScope.launch {
            apiKeyRepository.selectVoiceName(voiceName)
            logger.log("VOICE", "Selected Gemini voice preset -> $voiceName")
        }
    }

    fun setFaceAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            apiKeyRepository.setFaceAnimationEnabled(enabled)
            logger.log("AVATAR", "Facial lip/eye animation ${if (enabled) "enabled" else "paused"}")
        }
    }

    private val _hasMicPermission = MutableStateFlow(audioEngine.hasRecordPermission())
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _micPermissionPermanentlyDenied = MutableStateFlow(false)
    val micPermissionPermanentlyDenied: StateFlow<Boolean> = _micPermissionPermanentlyDenied.asStateFlow()

    private val _hasCameraPermission = MutableStateFlow(checkCameraPermission())
    val hasCameraPermission: StateFlow<Boolean> = _hasCameraPermission.asStateFlow()

    private val _cameraPermissionPermanentlyDenied = MutableStateFlow(false)
    val cameraPermissionPermanentlyDenied: StateFlow<Boolean> = _cameraPermissionPermanentlyDenied.asStateFlow()

    private val _hasContactsPermission = MutableStateFlow(deviceActions.hasContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _hasCallPermission = MutableStateFlow(deviceActions.hasCallPhonePermission())
    val hasCallPermission: StateFlow<Boolean> = _hasCallPermission.asStateFlow()

    private val _hasSmsPermission = MutableStateFlow(deviceActions.hasSendSmsPermission())
    val hasSmsPermission: StateFlow<Boolean> = _hasSmsPermission.asStateFlow()

    private val _isWhatsAppAutoSendEnabled = MutableStateFlow(deviceActions.isWhatsAppAutoSendEnabled())
    val isWhatsAppAutoSendEnabled: StateFlow<Boolean> = _isWhatsAppAutoSendEnabled.asStateFlow()

    private val _isBackgroundRestricted = MutableStateFlow(checkBackgroundRestricted())
    val isBackgroundRestricted: StateFlow<Boolean> = _isBackgroundRestricted.asStateFlow()

    private fun checkCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkBackgroundRestricted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val am = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return am?.isBackgroundRestricted == true
    }

    fun refreshPermissions() {
        _hasMicPermission.value = audioEngine.hasRecordPermission()
        if (_hasMicPermission.value) {
            _micPermissionPermanentlyDenied.value = false
        }
        _hasCameraPermission.value = checkCameraPermission()
        if (_hasCameraPermission.value) {
            _cameraPermissionPermanentlyDenied.value = false
        }
        _hasContactsPermission.value = deviceActions.hasContactsPermission()
        if (_hasContactsPermission.value) {
            _needsContactsPrompt.value = false
            liveManager.resumePendingContactAction()
        }
        val callNow = deviceActions.hasCallPhonePermission()
        _hasCallPermission.value = callNow
        if (callNow) {
            _needsCallPrompt.value = false
            liveManager.resumePendingCallAction(true)
        }
        val smsNow = deviceActions.hasSendSmsPermission()
        _hasSmsPermission.value = smsNow
        if (smsNow) {
            _needsSmsPrompt.value = false
            liveManager.resumePendingSmsAction(true)
        }
        val waAutoSendNow = deviceActions.isWhatsAppAutoSendEnabled()
        _isWhatsAppAutoSendEnabled.value = waAutoSendNow
        if (waAutoSendNow) {
            _needsWhatsAppAutoSendPrompt.value = false
        }
        _isBackgroundRestricted.value = checkBackgroundRestricted()
        audioEngine.refreshAudioDevices(emitToastOnChange = false)
    }

    fun onMicPermissionResult(granted: Boolean, permanentlyDenied: Boolean = false) {
        _hasMicPermission.value = granted
        if (granted) {
            _micPermissionPermanentlyDenied.value = false
            logger.log("PERMISSION", "Microphone permission granted")
            if (_savedApiKey.value.isNotBlank() || hasFirebaseConfig) {
                startVoiceSession()
            } else {
                _showApiKeyDialog.value = true
            }
        } else {
            _micPermissionPermanentlyDenied.value = permanentlyDenied
            logger.log(
                "PERMISSION",
                if (permanentlyDenied) {
                    "Microphone permission needs to be enabled in App Settings"
                } else {
                    "Microphone permission not granted yet; tap Allow Mic to try again"
                },
                isError = false
            )
        }
    }

    fun onCameraPermissionResult(granted: Boolean, permanentlyDenied: Boolean = false) {
        _hasCameraPermission.value = granted
        if (granted) {
            _cameraPermissionPermanentlyDenied.value = false
            _isCameraActive.value = true
            logger.log("PERMISSION", "Camera permission granted -> Live Camera Vision enabled")
            if (assistantState.value == AssistantState.IDLE || assistantState.value == AssistantState.ERROR) {
                startVoiceSession()
            }
        } else {
            _cameraPermissionPermanentlyDenied.value = permanentlyDenied
            _isCameraActive.value = false
            logger.log("PERMISSION", "Camera permission not granted by user", isError = false)
        }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        _hasContactsPermission.value = granted
        _needsContactsPrompt.value = false
        if (granted) {
            logger.log("PERMISSION", "Contacts permission granted")
            liveManager.resumePendingContactAction()
        } else {
            logger.log("PERMISSION", "Contacts permission not granted by user", isError = false)
        }
    }

    fun onCallPermissionResult(granted: Boolean) {
        _hasCallPermission.value = granted
        _needsCallPrompt.value = false
        logger.log(
            "PERMISSION",
            if (granted) "Phone Call permission granted" else "Phone Call permission denied -> opening dialer instead"
        )
        liveManager.resumePendingCallAction(granted)
    }

    fun onSmsPermissionResult(granted: Boolean) {
        _hasSmsPermission.value = granted
        _needsSmsPrompt.value = false
        logger.log(
            "PERMISSION",
            if (granted) "SMS permission granted" else "SMS permission denied -> opening Messages app instead"
        )
        liveManager.resumePendingSmsAction(granted)
    }

    fun dismissContactsPrompt() {
        _needsContactsPrompt.value = false
    }

    fun dismissCallPrompt() {
        _needsCallPrompt.value = false
        liveManager.resumePendingCallAction(false)
    }

    fun dismissSmsPrompt() {
        _needsSmsPrompt.value = false
        liveManager.resumePendingSmsAction(false)
    }

    fun dismissWhatsAppAutoSendPrompt() {
        _needsWhatsAppAutoSendPrompt.value = false
    }

    fun toggleCamera() {
        if (_isCameraActive.value) {
            _isCameraActive.value = false
            logger.log("CAMERA", "Live Camera turned off")
        } else {
            if (!checkCameraPermission()) {
                logger.log("CAMERA", "Camera permission required")
                return
            }
            _isCameraActive.value = true
            logger.log("CAMERA", "Live Camera enabled (front=${_isFrontCamera.value})")
            if (assistantState.value == AssistantState.IDLE || assistantState.value == AssistantState.ERROR) {
                startVoiceSession()
            }
        }
    }

    fun stopCamera() {
        _isCameraActive.value = false
    }

    fun flipCamera() {
        _isFrontCamera.value = !_isFrontCamera.value
        logger.log("CAMERA", "Switched camera -> ${if (_isFrontCamera.value) "Front" else "Rear"}")
    }

    fun onLiveCameraFrame(jpegBytes: ByteArray) {
        if (!_isCameraActive.value) return
        liveManager.sendLiveCameraFrame(jpegBytes)
    }

    fun toggleVoiceSession() {
        when (assistantState.value) {
            AssistantState.IDLE, AssistantState.ERROR -> {
                if (_savedApiKey.value.isBlank() && !hasFirebaseConfig) {
                    _showApiKeyDialog.value = true
                } else {
                    startVoiceSession()
                }
            }
            AssistantState.CONNECTING, AssistantState.LISTENING, AssistantState.SPEAKING -> stopVoiceSession()
        }
    }

    fun startVoiceSession() {
        refreshPermissions()
        if (!_hasMicPermission.value) {
            logger.log("PERMISSION", "Microphone permission required before starting Live session")
            return
        }
        if (_savedApiKey.value.isBlank() && !hasFirebaseConfig) {
            _showApiKeyDialog.value = true
            return
        }
        viewModelScope.launch {
            liveManager.startSession()
        }
    }

    fun stopVoiceSession() {
        viewModelScope.launch {
            liveManager.stopSession()
        }
    }

    fun triggerVoiceHint(promptText: String) {
        val lower = promptText.lowercase()
        when {
            "cute" in lower || "blush" in lower || "sharma" in lower ->
                liveManager.setEmotionManually(com.example.ui.ArushiEmotion.SHY)
            "gussa" in lower || "angry" in lower ->
                liveManager.setEmotionManually(com.example.ui.ArushiEmotion.ANGRY)
        }
        val state = assistantState.value
        if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
            viewModelScope.launch {
                liveManager.sendQuickVoiceHintPrompt(promptText)
            }
        } else if (state == AssistantState.IDLE || state == AssistantState.ERROR) {
            pendingPromptToSend = promptText
            startVoiceSession()
        }
    }

    fun continueFromLastSession() {
        triggerVoiceHint("Hum pichli baar jahan baat chhodi thi, wahin se aage continue karo aur yaad dilao hum kya baat kar rahe the.")
    }

    fun deleteMemoryFact(factKey: String) {
        viewModelScope.launch {
            memoryRepository.deleteFact(factKey)
        }
    }

    fun clearMemoryHistory() {
        viewModelScope.launch {
            memoryRepository.clearAllMemoryAndHistory()
            logger.log("MEMORY", "Cleared saved conversation history and facts")
        }
    }

    fun startVoiceEnrollmentRecording() {
        refreshPermissions()
        if (!_hasMicPermission.value) {
            _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                statusMessage = "Please allow Microphone permission first."
            )
            return
        }
        viewModelScope.launch {
            if (assistantState.value != AssistantState.IDLE && assistantState.value != AssistantState.ERROR) {
                liveManager.stopSession()
                delay(150)
            }
            stopVoiceIdCaptureOnly()

            val step = _voiceEnrollmentState.value.currentStep
            if (step == 0) {
                enrollmentFrames.clear()
            }

            val stepFrames = mutableListOf<FrameFeatures>()
            var stepFinished = false
            val requiredFramesPerStep = 65
            _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                isRecordingStep = true,
                isTestingVoice = false,
                stepProgress = 0f,
                statusMessage = "Speak the phrase naturally…"
            )

            audioEngine.startMicrophoneCapture { pcmBytes ->
                if (!_voiceEnrollmentState.value.isRecordingStep) return@startMicrophoneCapture
                val extracted = VoiceprintEngine.extractVoicedFrames(pcmBytes, minEnergyThreshold = 0.006f)
                if (extracted.isNotEmpty()) {
                    var completedSnapshot: List<FrameFeatures>? = null
                    synchronized(stepFrames) {
                        if (stepFinished) return@startMicrophoneCapture
                        stepFrames.addAll(extracted)
                        val progress = (stepFrames.size.toFloat() / requiredFramesPerStep.toFloat()).coerceIn(0f, 1f)
                        _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(stepProgress = progress)
                        if (stepFrames.size >= requiredFramesPerStep) {
                            stepFinished = true
                            completedSnapshot = stepFrames.toList()
                        }
                    }
                    completedSnapshot?.let { finishEnrollmentStep(it) }
                }
            }

            voiceCaptureTimeoutJob?.cancel()
            voiceCaptureTimeoutJob = viewModelScope.launch {
                delay(7_500)
                var timedOutSnapshot: List<FrameFeatures>? = null
                var insufficient = false
                synchronized(stepFrames) {
                    if (!stepFinished && _voiceEnrollmentState.value.isRecordingStep) {
                        stepFinished = true
                        if (stepFrames.size >= 20) {
                            timedOutSnapshot = stepFrames.toList()
                        } else {
                            insufficient = true
                        }
                    }
                }
                if (timedOutSnapshot != null) {
                    finishEnrollmentStep(timedOutSnapshot!!)
                } else if (insufficient) {
                    audioEngine.stopMicrophoneCapture()
                    _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                        isRecordingStep = false,
                        stepProgress = 0f,
                        statusMessage = "Voice was too quiet or short. Speak clearly at normal distance and try again."
                    )
                }
            }
        }
    }

    private fun finishEnrollmentStep(capturedStepFrames: List<FrameFeatures>) {
        voiceCaptureTimeoutJob?.cancel()
        audioEngine.stopMicrophoneCapture()
        synchronized(enrollmentFrames) {
            enrollmentFrames.addAll(capturedStepFrames)
        }
        val state = _voiceEnrollmentState.value
        val nextCompleted = state.completedSteps + 1
        if (nextCompleted >= state.totalSteps) {
            val profile = synchronized(enrollmentFrames) {
                VoiceprintEngine.buildProfile(enrollmentFrames.toList())
            }
            if (profile != null) {
                viewModelScope.launch {
                    voiceProfileRepository.saveVoiceProfile(profile)
                    liveManager.updateActiveVoiceProfile(profile)
                    logger.log(
                        "VOICE_ID",
                        "Saved owner voiceprint (${profile.enrolledFrames} voiced frames, calibrated=${"%.2f".format(VoiceprintEngine.effectiveThreshold(profile))})"
                    )
                    _voiceEnrollmentState.value = VoiceEnrollmentUiState(
                        currentStep = 0,
                        completedSteps = 3,
                        statusMessage = "Voice ID saved! Crowd Shield & Voice Confirmation are now ON."
                    )
                }
            } else {
                enrollmentFrames.clear()
                _voiceEnrollmentState.value = VoiceEnrollmentUiState(
                    statusMessage = "Could not extract clear speech. Please re-record in a quieter spot."
                )
            }
        } else {
            _voiceEnrollmentState.value = state.copy(
                currentStep = nextCompleted,
                completedSteps = nextCompleted,
                isRecordingStep = false,
                stepProgress = 0f,
                statusMessage = "Sample $nextCompleted saved! Record sample ${nextCompleted + 1} of ${state.totalSteps}."
            )
        }
    }

    fun toggleLiveVoiceTest() {
        if (_voiceEnrollmentState.value.isTestingVoice) {
            stopVoiceIdCaptureOnly()
            return
        }
        val currentProfile = voiceProfile.value ?: return
        refreshPermissions()
        if (!_hasMicPermission.value) return

        viewModelScope.launch {
            if (assistantState.value != AssistantState.IDLE && assistantState.value != AssistantState.ERROR) {
                liveManager.stopSession()
                delay(150)
            }
            stopVoiceIdCaptureOnly()

            val window = ArrayDeque<FrameFeatures>(28)
            var silentChunkStreak = 0
            _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                isTestingVoice = true,
                isRecordingStep = false,
                liveTestMatched = null,
                liveTestScore = 0f,
                statusMessage = "Speak now to verify your Voice ID…"
            )

            audioEngine.startMicrophoneCapture { pcmBytes ->
                if (!_voiceEnrollmentState.value.isTestingVoice) return@startMicrophoneCapture
                val frames = VoiceprintEngine.extractVoicedFrames(pcmBytes, minEnergyThreshold = 0.006f)
                if (frames.isEmpty()) {
                    silentChunkStreak++
                    if (silentChunkStreak >= 2 && window.isNotEmpty()) {
                        window.clear()
                    }
                    return@startMicrophoneCapture
                }
                silentChunkStreak = 0
                for (f in frames) {
                    if (window.size >= 28) window.removeFirst()
                    window.addLast(f)
                }
                if (window.size >= 6) {
                    val activeProfile = voiceProfile.value ?: currentProfile
                    val result = VoiceprintEngine.scoreFramesAgainstProfile(window.toList(), activeProfile)
                    _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                        liveTestMatched = result.matched,
                        liveTestScore = result.score,
                        statusMessage = if (result.matched) {
                            "Voice Confirmed (${(result.score * 100).toInt()}%) — Owner recognized!"
                        } else {
                            "Different Voice Blocked (${(result.score * 100).toInt()}%)"
                        }
                    )
                }
            }
        }
    }

    fun stopVoiceIdCaptureOnly() {
        voiceCaptureTimeoutJob?.cancel()
        if (_voiceEnrollmentState.value.isRecordingStep || _voiceEnrollmentState.value.isTestingVoice) {
            audioEngine.stopMicrophoneCapture()
            _voiceEnrollmentState.value = _voiceEnrollmentState.value.copy(
                isRecordingStep = false,
                isTestingVoice = false
            )
        }
    }

    fun restartVoiceEnrollment() {
        stopVoiceIdCaptureOnly()
        enrollmentFrames.clear()
        _voiceEnrollmentState.value = VoiceEnrollmentUiState()
    }

    fun setVoiceLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            voiceProfileRepository.updateSettings(enabled = enabled)
            logger.log("VOICE_ID", "Crowd Shield lock ${if (enabled) "ENABLED" else "DISABLED"}")
        }
    }

    fun setVoiceLockStrictness(strictness: VoiceLockStrictness) {
        viewModelScope.launch {
            voiceProfileRepository.updateSettings(strictness = strictness)
            logger.log("VOICE_ID", "Crowd Shield strictness -> ${strictness.name}")
        }
    }

    fun setRequireStartConfirmation(required: Boolean) {
        viewModelScope.launch {
            voiceProfileRepository.updateSettings(requireStartConfirmation = required)
        }
    }

    fun deleteVoiceProfile() {
        stopVoiceIdCaptureOnly()
        enrollmentFrames.clear()
        viewModelScope.launch {
            voiceProfileRepository.clearVoiceProfile()
            _voiceEnrollmentState.value = VoiceEnrollmentUiState(
                statusMessage = "Voice ID removed."
            )
            logger.log("VOICE_ID", "Deleted owner Voice ID")
        }
    }

    fun testSpeaker440Hz() {
        viewModelScope.launch {
            audioEngine.playDiagnosticTone440Hz()
        }
    }

    fun clearLogs() {
        logger.clear()
    }

    override fun onCleared() {
        super.onCleared()
        liveManager.release()
    }
}
