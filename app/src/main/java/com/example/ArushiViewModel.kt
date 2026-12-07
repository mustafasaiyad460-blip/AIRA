package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.AndroidDeviceActions
import com.example.actions.DeviceActionResult
import com.example.audio.ArushiAudioEngine
import com.example.audio.PipelineLogEntry
import com.example.audio.PipelineLogger
import com.example.data.ApiKeyRepository
import com.example.live.ArushiLiveManager
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.media.ArushiAttachment
import com.example.media.DocumentAttachmentProcessor
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ArushiViewModel(application: Application) : AndroidViewModel(application) {
    private val logger = PipelineLogger()
    private val audioEngine = ArushiAudioEngine(application, logger)
    private val apiKeyRepository = ApiKeyRepository(application)

    private val _needsContactsPrompt = MutableStateFlow(false)
    val needsContactsPrompt: StateFlow<Boolean> = _needsContactsPrompt.asStateFlow()

    private val deviceActions = AndroidDeviceActions(
        context = application,
        logger = logger,
        onRequestContactsPermission = {
            _needsContactsPrompt.value = true
        }
    )

    private val liveManager = ArushiLiveManager(
        context = application,
        audioEngine = audioEngine,
        deviceActions = deviceActions,
        apiKeyRepository = apiKeyRepository,
        logger = logger
    )

    val assistantState: StateFlow<AssistantState> = liveManager.assistantState
    val emotion: StateFlow<com.example.ui.ArushiEmotion> = liveManager.emotion
    val errorMessage: StateFlow<String?> = liveManager.errorMessage
    val transcript: StateFlow<LiveTranscriptSnapshot> = liveManager.transcript
    val lastAction: StateFlow<DeviceActionResult?> = liveManager.lastAction
    val micLevel: StateFlow<Float> = audioEngine.micLevel
    val speakerLevel: StateFlow<Float> = audioEngine.speakerLevel
    val pipelineLogs: StateFlow<List<PipelineLogEntry>> = logger.logs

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

    val hasFirebaseConfig: Boolean = FirebaseApp.getApps(application).isNotEmpty()

    init {
        viewModelScope.launch {
            apiKeyRepository.apiKeyFlow.collect { key ->
                _savedApiKey.value = key
                _isApiKeyLoaded.value = true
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
                val pending = pendingAttachmentToSend
                if (state == AssistantState.LISTENING && pending != null) {
                    pendingAttachmentToSend = null
                    liveManager.showAttachmentToArushi(pending)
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
                } else {
                    pendingAttachmentToSend = attachment
                    if (_savedApiKey.value.isBlank() && !hasFirebaseConfig) {
                        _showApiKeyDialog.value = true
                    } else if (_hasMicPermission.value) {
                        liveManager.startSession()
                    }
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
        if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
            viewModelScope.launch {
                liveManager.showAttachmentToArushi(attachment)
            }
        } else {
            pendingAttachmentToSend = attachment
            startVoiceSession()
        }
    }

    fun clearCurrentAttachment() {
        _currentAttachment.value = null
        pendingAttachmentToSend = null
    }

    fun setEmotionPreview(emotion: com.example.ui.ArushiEmotion) {
        liveManager.setEmotionManually(emotion)
    }

    private val _hasMicPermission = MutableStateFlow(audioEngine.hasRecordPermission())
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _micPermissionPermanentlyDenied = MutableStateFlow(false)
    val micPermissionPermanentlyDenied: StateFlow<Boolean> = _micPermissionPermanentlyDenied.asStateFlow()

    private val _hasContactsPermission = MutableStateFlow(deviceActions.hasContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _isBackgroundRestricted = MutableStateFlow(checkBackgroundRestricted())
    val isBackgroundRestricted: StateFlow<Boolean> = _isBackgroundRestricted.asStateFlow()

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
        _hasContactsPermission.value = deviceActions.hasContactsPermission()
        if (_hasContactsPermission.value) {
            _needsContactsPrompt.value = false
            liveManager.resumePendingContactAction()
        }
        _isBackgroundRestricted.value = checkBackgroundRestricted()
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

    fun dismissContactsPrompt() {
        _needsContactsPrompt.value = false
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
            startVoiceSession()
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
