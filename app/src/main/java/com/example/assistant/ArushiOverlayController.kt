package com.example.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.actions.AndroidDeviceActions
import com.example.audio.ArushiAudioEngine
import com.example.audio.AudioOutputMode
import com.example.audio.AudioRouteState
import com.example.audio.PipelineLogger
import com.example.data.ApiKeyRepository
import com.example.data.VoiceProfileRepository
import com.example.data.memory.ArushiMemoryRepository
import com.example.live.ArushiLiveManager
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.media.ArushiAttachment
import com.example.media.AttachmentKind
import com.example.ui.ArushiEmotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Coordinates the live voice session, mic mute toggle, optional captured screen sharing,
 * and clean teardown inside the Default Digital Assistant floating overlay.
 */
class ArushiOverlayController(
    private val context: Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val logger = PipelineLogger()
    private val audioEngine = ArushiAudioEngine(appContext, logger)
    private val apiKeyRepository = ApiKeyRepository(appContext)
    private val memoryRepository = ArushiMemoryRepository(appContext)
    private val voiceProfileRepository = VoiceProfileRepository(appContext)

    private val _overlayNotice = MutableStateFlow<String?>(null)
    val overlayNotice: StateFlow<String?> = _overlayNotice.asStateFlow()

    private val deviceActions = AndroidDeviceActions(
        context = appContext,
        logger = logger,
        onRequestContactsPermission = {
            _overlayNotice.value = "Open Arushi to allow Contacts permission."
        },
        onRequestCallPermission = {
            _overlayNotice.value = "Open Arushi to allow Phone Call permission."
        },
        onRequestSmsPermission = {
            _overlayNotice.value = "Open Arushi to allow SMS permission."
        },
        onNeedsWhatsAppAutoSendSetup = {
            _overlayNotice.value = "Enable WhatsApp Auto-Send inside Arushi settings."
        }
    )

    private val liveManager = ArushiLiveManager(
        context = appContext,
        audioEngine = audioEngine,
        deviceActions = deviceActions,
        apiKeyRepository = apiKeyRepository,
        memoryRepository = memoryRepository,
        voiceProfileRepository = voiceProfileRepository,
        logger = logger
    )

    val assistantState: StateFlow<AssistantState> = liveManager.assistantState
    val emotion: StateFlow<ArushiEmotion> = liveManager.emotion
    val transcript: StateFlow<LiveTranscriptSnapshot> = liveManager.transcript
    val errorMessage: StateFlow<String?> = liveManager.errorMessage
    val requiresApiKey: StateFlow<Boolean> = liveManager.requiresApiKey
    val micLevel: StateFlow<Float> = audioEngine.micLevel
    val speakerLevel: StateFlow<Float> = audioEngine.speakerLevel
    val isMicMuted: StateFlow<Boolean> = audioEngine.isMicMuted
    val audioRouteState: StateFlow<AudioRouteState> = audioEngine.audioRouteState
    val isSendingText: StateFlow<Boolean> = liveManager.isSendingText
    val currentSessionId: StateFlow<String> = liveManager.currentSessionId

    private val _hasMicPermission = MutableStateFlow(checkMicPermission())
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _capturedScreenAvailable = MutableStateFlow(false)
    val capturedScreenAvailable: StateFlow<Boolean> = _capturedScreenAvailable.asStateFlow()

    private val _assistScreenText = MutableStateFlow<String?>(null)
    val assistScreenText: StateFlow<String?> = _assistScreenText.asStateFlow()

    private val _shareScreenEnabled = MutableStateFlow(false)
    val shareScreenEnabled: StateFlow<Boolean> = _shareScreenEnabled.asStateFlow()

    private val _screenSentForCurrentShow = MutableStateFlow(false)
    val screenSentForCurrentShow: StateFlow<Boolean> = _screenSentForCurrentShow.asStateFlow()

    private val _isTypeModeOpen = MutableStateFlow(false)
    val isTypeModeOpen: StateFlow<Boolean> = _isTypeModeOpen.asStateFlow()

    private val _isQuickMenuOpen = MutableStateFlow(false)
    val isQuickMenuOpen: StateFlow<Boolean> = _isQuickMenuOpen.asStateFlow()

    @Volatile
    private var latestScreenBitmap: Bitmap? = null

    @Volatile
    private var pendingAutoSendScreen = false

    private var sessionStartJob: Job? = null
    private var sessionStopJob: Job? = null

    init {
        scope.launch {
            liveManager.assistantState.collect { state ->
                if (state == AssistantState.LISTENING && pendingAutoSendScreen) {
                    pendingAutoSendScreen = false
                    sendCapturedScreenInternal(customQuestion = null)
                }
            }
        }
        scope.launch {
            voiceProfileRepository.voiceProfileFlow.collect { profile ->
                liveManager.updateActiveVoiceProfile(profile)
            }
        }
        scope.launch {
            apiKeyRepository.customizationFlow.collect { prefs ->
                liveManager.updateCustomization(prefs, reconnectIfVoiceChanged = false)
            }
        }
    }

    private fun checkMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun onOverlayShown() {
        _hasMicPermission.value = checkMicPermission()
        _overlayNotice.value = null
        _isQuickMenuOpen.value = false
        _screenSentForCurrentShow.value = false
        audioEngine.refreshAudioDevices(emitToastOnChange = false)
        audioEngine.setMicrophoneMuted(false)

        if (!_hasMicPermission.value) {
            logger.log("OVERLAY", "RECORD_AUDIO permission missing; prompting user inside overlay")
            return
        }

        sessionStartJob?.cancel()
        sessionStartJob = scope.launch {
            sessionStopJob?.join()
            liveManager.startSession(useForegroundService = false)
        }
    }

    fun onMicPermissionGranted() {
        _hasMicPermission.value = checkMicPermission()
        if (_hasMicPermission.value) {
            _overlayNotice.value = null
            scope.launch {
                liveManager.startSession(useForegroundService = false)
            }
        }
    }

    fun onScreenshotReceived(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) {
            latestScreenBitmap = null
            _capturedScreenAvailable.value = false
            return
        }
        val copy = runCatching {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull() ?: return
        latestScreenBitmap = copy
        _capturedScreenAvailable.value = true
        logger.log("OVERLAY", "Captured screen bitmap received (${copy.width}x${copy.height})")
        if (_shareScreenEnabled.value && !_screenSentForCurrentShow.value) {
            triggerShareScreenNow()
        }
    }

    fun onAssistContextReceived(screenText: String?) {
        val cleaned = screenText?.trim()?.take(2500)?.takeIf { it.isNotEmpty() }
        _assistScreenText.value = cleaned
        if (cleaned != null) {
            logger.log("OVERLAY", "Assist screen text received (${cleaned.length} chars)")
        }
    }

    fun toggleShareScreen() {
        val hasContext = _capturedScreenAvailable.value || !_assistScreenText.value.isNullOrBlank()
        val next = !_shareScreenEnabled.value
        _shareScreenEnabled.value = next
        _isQuickMenuOpen.value = false
        if (next) {
            if (!hasContext) {
                _shareScreenEnabled.value = false
                _overlayNotice.value = "No screen context received. Enable 'Use text from screen' or 'Use screenshot' in Default assistant settings."
                return
            }
            triggerShareScreenNow()
        } else {
            _overlayNotice.value = null
        }
    }

    fun triggerShareScreenNow() {
        _isQuickMenuOpen.value = false
        val hasScreenshot = _capturedScreenAvailable.value && latestScreenBitmap != null
        val screenText = _assistScreenText.value
        if (!hasScreenshot && screenText.isNullOrBlank()) {
            _overlayNotice.value = "Enable screen context or screenshot in Default assistant settings."
            return
        }
        _shareScreenEnabled.value = true
        if (hasScreenshot) {
            if (assistantState.value == AssistantState.LISTENING || assistantState.value == AssistantState.SPEAKING) {
                scope.launch {
                    val prompt = if (!screenText.isNullOrBlank()) {
                        "Look at my current screen and this visible text to help answer my question:\n$screenText"
                    } else {
                        "Look at my current screen and help me understand what's on it or answer my question."
                    }
                    sendCapturedScreenInternal(customQuestion = prompt)
                }
            } else {
                pendingAutoSendScreen = true
                _overlayNotice.value = "Screen ready — sharing as soon as Arushi connects."
            }
        } else if (!screenText.isNullOrBlank()) {
            scope.launch {
                _screenSentForCurrentShow.value = true
                _overlayNotice.value = "Shared screen text with Arushi"
                liveManager.sendTypedChatMessage(
                    text = "Here is text from the screen I'm currently viewing. Briefly summarize or be ready to answer about it:\n$screenText",
                    attachment = null
                )
            }
        }
    }

    private suspend fun sendCapturedScreenInternal(customQuestion: String?) {
        val bitmap = latestScreenBitmap ?: return
        if (bitmap.isRecycled) return
        val attachment = withContext(Dispatchers.IO) {
            val maxDim = 1080
            val largest = max(bitmap.width, bitmap.height)
            val scaled = if (largest > maxDim) {
                val ratio = maxDim.toFloat() / largest.toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                    (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            val jpegBytes = out.toByteArray()
            ArushiAttachment(
                displayName = "Current Screen",
                kind = AttachmentKind.IMAGE,
                pageImages = listOf(jpegBytes),
                previewBitmap = scaled.asImageBitmap(),
                totalPages = 1,
                analyzedPages = 1
            )
        }
        _screenSentForCurrentShow.value = true
        _overlayNotice.value = "Shared current screen with Arushi"
        liveManager.showAttachmentToArushi(attachment, customQuestion)
    }

    fun toggleMicrophoneButton() {
        _isQuickMenuOpen.value = false
        if (!checkMicPermission()) {
            _hasMicPermission.value = false
            return
        }
        when (assistantState.value) {
            AssistantState.IDLE, AssistantState.ERROR -> {
                audioEngine.setMicrophoneMuted(false)
                scope.launch {
                    liveManager.startSession(useForegroundService = false)
                }
            }
            AssistantState.SPEAKING,
            AssistantState.STANDBY -> {
                liveManager.interruptAndListen()
                _overlayNotice.value = null
            }
            AssistantState.CONNECTING,
            AssistantState.LISTENING -> {
                val muted = audioEngine.toggleMicrophoneMuted()
                _overlayNotice.value = if (muted) "Microphone muted" else null
            }
        }
    }

    fun toggleTypeMode() {
        val next = !_isTypeModeOpen.value
        _isTypeModeOpen.value = next
        _isQuickMenuOpen.value = false
        if (next) {
            _overlayNotice.value = null
        }
    }

    fun closeTypeMode() {
        _isTypeModeOpen.value = false
    }

    fun sendTypedPrompt(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        _overlayNotice.value = null
        scope.launch {
            liveManager.sendTypedChatMessage(text = cleaned, attachment = null)
        }
    }

    fun toggleQuickMenu() {
        _isQuickMenuOpen.value = !_isQuickMenuOpen.value
    }

    fun dismissQuickMenu() {
        _isQuickMenuOpen.value = false
    }

    fun toggleAudioOutputMode() {
        val next = if (audioRouteState.value.mode == AudioOutputMode.EARPHONE) {
            AudioOutputMode.SPEAKER
        } else {
            AudioOutputMode.EARPHONE
        }
        audioEngine.setAudioMode(next)
        _overlayNotice.value = if (next == AudioOutputMode.EARPHONE) {
            "Audio routed to Earphone"
        } else {
            "Audio routed to Speaker"
        }
        _isQuickMenuOpen.value = false
    }

    fun openFullApp(
        sessionId: String? = null,
        draftText: String? = null,
        onAfterLaunch: () -> Unit
    ) {
        _isQuickMenuOpen.value = false
        val targetSessionId = sessionId?.takeIf { it.isNotBlank() } ?: currentSessionId.value
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_CHAT, true)
            if (targetSessionId.isNotBlank()) {
                putExtra(MainActivity.EXTRA_SESSION_ID, targetSessionId)
            }
            if (!draftText.isNullOrBlank()) {
                putExtra(MainActivity.EXTRA_DRAFT_TEXT, draftText.trim())
            }
        }
        runCatching { appContext.startActivity(intent) }
        onAfterLaunch()
    }

    fun openAssistantSettings(onAfterLaunch: () -> Unit) {
        _isQuickMenuOpen.value = false
        ArushiVoiceInteractionService.openAssistantSettings(appContext)
        onAfterLaunch()
    }

    private fun clearOverlayTransientState() {
        _isQuickMenuOpen.value = false
        _isTypeModeOpen.value = false
        pendingAutoSendScreen = false
        _shareScreenEnabled.value = false
        _screenSentForCurrentShow.value = false
        _overlayNotice.value = null
        latestScreenBitmap = null
        _capturedScreenAvailable.value = false
        _assistScreenText.value = null
    }

    fun onOverlayHidden() {
        clearOverlayTransientState()
        sessionStartJob?.cancel()
        sessionStartJob = null
        val previousStop = sessionStopJob
        sessionStopJob = scope.launch {
            previousStop?.join()
            liveManager.stopSession()
        }
    }

    fun release() {
        clearOverlayTransientState()
        sessionStartJob?.cancel()
        sessionStartJob = null
        sessionStopJob?.cancel()
        sessionStopJob = null
        liveManager.release()
        scope.cancel()
    }
}
