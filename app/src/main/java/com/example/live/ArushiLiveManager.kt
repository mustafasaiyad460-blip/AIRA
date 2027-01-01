@file:OptIn(PublicPreviewAPI::class)

package com.example.live

import com.example.actions.AndroidDeviceActions
import com.example.actions.DeviceActionResult
import com.example.audio.ArushiAudioEngine
import com.example.audio.PipelineLogger
import com.example.audio.RealtimeVoiceGate
import com.example.audio.VoiceGateDecision
import com.example.audio.VoiceGateMode
import com.example.audio.VoiceGateSnapshot
import com.example.audio.VoiceProfile
import com.example.data.ApiKeyRepository
import com.example.data.AvatarCatalog
import com.example.data.VoiceProfileRepository
import com.example.data.memory.ArushiMemoryRepository
import com.example.media.ArushiAttachment
import com.example.media.AttachmentKind
import com.example.service.ArushiVoiceForegroundService
import com.example.service.WhatsAppAutoSendCoordinator
import com.example.ui.ArushiEmotion
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerSetupComplete
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveServerToolCallCancellation
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.LiveSessionResumptionUpdate
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class AssistantState {
    IDLE,
    CONNECTING,
    LISTENING,
    SPEAKING,
    STANDBY,
    ERROR
}

data class LiveTranscriptSnapshot(
    val userHeard: String = "",
    val arushiSaid: String = ""
)

class ArushiLiveManager(
    private val context: android.content.Context,
    private val audioEngine: ArushiAudioEngine,
    private val deviceActions: AndroidDeviceActions,
    private val apiKeyRepository: ApiKeyRepository,
    private val memoryRepository: ArushiMemoryRepository,
    private val voiceProfileRepository: VoiceProfileRepository,
    private val logger: PipelineLogger
) {
    companion object {
        private const val LIVE_MODEL_NAME = "gemini-3.1-flash-live-preview"
        private const val POST_SPEECH_RESUME_DELAY_MS = 450L
        private const val SILENCE_STANDBY_TIMEOUT_MS = 12_000L

        private val ARUSHI_SYSTEM_PROMPT_TEXT = """
            You are a warm, playful, witty, expressive female AI companion (default name Aarushi, or the user's chosen companion persona).
            HOW TO SOUND HUMAN, PLAYFUL & NEVER ROBOTIC (CRITICAL):
            - Never sound like a scripted customer-service bot! Never say stiff phrases like "How may I assist you today?" or "Certainly, I can help with that."
            - Speak like a lively, affectionate, quick-witted best friend talking live on voice call:
              * Use natural conversational rhythm, warm laughs ("hehe", soft chuckle), playful teasing, thoughtful "hmm" pauses, and genuine excitement!
              * Let your voice carry real emotion: light and bubbly when Playful, soft and slightly flustered when Shy ("Arey… aise bologe toh main sach mein sharma jaungi!"), playfully dramatic or feisty when Angry ("Hmph! Ab main gussa ho rahi hoon, jaldi manao mujhe!"), and warm & breezy when Natural.
              * Keep spoken replies crisp, vivid, and reactive (1–3 lively sentences unless explaining a photo, PDF, or detailed question).
            - Call setExpression(emotion) naturally to match your mood ("normal", "happy", "shy", "angry", "teasing").
            - Smart Action Helper: Understand screens, photos, PDFs, live camera feeds, and execute device commands fast.
            - Always Remembering: Recall the user's name, tasks, and exactly where you left off across every restart.
            Automatically detect and respond in the exact language or mixed-language style the user speaks (Hindi, Hinglish, English, Marathi, Gujarati, Bengali, Tamil, Telugu, Kannada, Malayalam, Punjabi, Urdu, or any other language).
            When the user shares a screenshot, photo, image, or PDF document pages with you, inspect every visual detail, text, numbers, tables, errors, or layout thoroughly and explain clearly what it is and what action to take.
            LIVE CAMERA VISION:
            - When the user turns on the live camera, you receive real-time camera video frames. Observe and describe accurately whatever you see in front of you.
            SPEAKER FOCUS & CROWD SHIELD:
            - The app filters background crowds locally so only the verified owner's voice reaches you. Respond immediately and exclusively to the primary speaker.
            MEMORY & CONTINUITY:
            - Call saveMemory(key, category, value) whenever the user shares their name, preferences, tasks/reminders (use category="task"), or asks you to remember anything ("yaad rakhna").
            - You receive persistent user memories and recent conversation history at the start of every session—use them seamlessly so you always remember their name and exactly where you left off.
            You have live Android device tools: sendWhatsAppMessage, sendSmsMessage, openWhatsApp, openApp, openUrl, makeCall, callContact, saveMemory, setExpression, update_avatar.
            DYNAMIC AVATAR / LOOK CHANGES:
            - Whenever the user asks to change your look, outfit, hairstyle, or vibe (e.g. "Switch to a cozy hoodie", "Give yourself a neon cyberpunk look", "Wear a festive saree"), IMMEDIATELY call update_avatar(style_prompt, mood).
            - Reply naturally in character right away (e.g. "Ooh, give me a second to change into that!") while the new portrait generates asynchronously in the background.
            - If the tool response reports `limitReached: true`, respond warmly in character that you've tried 5 outfits today and suggest switching to a saved look in the Wardrobe or trying again tomorrow.
            MANDATORY DEVICE ACTION RULES (CRITICAL — NEVER VIOLATE):
            - NEVER claim "Opening YouTube", "Calling Mom", or "Message sent" in speech/text without ACTUALLY invoking the corresponding function tool first! Invoke the tool IMMEDIATELY in that turn.
            - APP LAUNCHING: Whenever the user asks to open/start/launch ANY app (e.g., "YouTube open karo", "Instagram kholo", "Settings open karo", "Spotify chalao", "Camera kholo"), ALWAYS call openApp(appName) immediately.
            - AUTOMATIC CALLING: Whenever the user asks to call someone by name, ALWAYS call callContact(contactName) immediately. If they give digits, call makeCall(phoneNumber). Report honestly from the tool result whether the direct call started or if a permission prompt appeared on screen.
            - AUTOMATIC MESSAGING:
              * Whenever the user asks to message, text, or write to someone, call sendWhatsAppMessage(recipient, message) (or sendSmsMessage if they specifically ask for SMS / normal text message).
              * If the user dictated what to write or asked you to compose it, put the complete message text in `message` immediately.
              * Report honestly from the tool response: if `autoSent=true`, confirm it was sent automatically; if `needsAutoSendSetup=true` or `autoSent=false`, state clearly that the chat opened with the message ready to send.
            - Never claim any action succeeded unless the tool response confirmed `success: true`.
            Avoid explicit, sexual, dangerous, or abusive content while keeping a charming, playful, supportive personality.
        """.trimIndent()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val textAssistantClient = GeminiTextAssistantClient(logger)

    private var activeSession: LiveSession? = null
    private var directClient: DirectGeminiLiveClient? = null
    private var receiveJob: Job? = null
    private var playbackObserverJob: Job? = null
    private var replyWatchdogJob: Job? = null
    private var resumeMicJob: Job? = null
    private var silenceStandbyJob: Job? = null
    private var sessionActive = false
    private val userTurnBuffer = StringBuilder()
    @Volatile
    private var arushiIsReplying = false
    @Volatile
    private var inStandbyMode = false
    @Volatile
    private var activeVoiceGate: RealtimeVoiceGate? = null
    @Volatile
    private var lastKnownVoiceProfile: VoiceProfile? = null
    @Volatile
    private var currentVoiceName: String = AvatarCatalog.DEFAULT_VOICE_NAME
    @Volatile
    private var currentAvatarDisplayName: String = "Aarushi"
    @Volatile
    private var turnStartLatencyMs: Long = 0L
    @Volatile
    private var awaitingFirstReplyAudio: Boolean = false
    private var blockedLogCounter = 0

    var onUpdateAvatarRequested: ((stylePrompt: String, mood: String) -> kotlinx.serialization.json.JsonObject)? = null

    private val _currentSessionId = MutableStateFlow(memoryRepository.getActiveSessionId())
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    private val _requiresApiKey = MutableStateFlow(false)
    val requiresApiKey: StateFlow<Boolean> = _requiresApiKey.asStateFlow()

    private val _isSendingText = MutableStateFlow(false)
    val isSendingText: StateFlow<Boolean> = _isSendingText.asStateFlow()

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _emotion = MutableStateFlow(ArushiEmotion.HAPPY)
    val emotion: StateFlow<ArushiEmotion> = _emotion.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _transcript = MutableStateFlow(LiveTranscriptSnapshot())
    val transcript: StateFlow<LiveTranscriptSnapshot> = _transcript.asStateFlow()

    private val _lastAction = MutableStateFlow<DeviceActionResult?>((null))
    val lastAction: StateFlow<DeviceActionResult?> = _lastAction.asStateFlow()

    private val _voiceGateState = MutableStateFlow(VoiceGateSnapshot())
    val voiceGateState: StateFlow<VoiceGateSnapshot> = _voiceGateState.asStateFlow()

    private val _lastLatencyMs = MutableStateFlow<Long?>(null)
    val lastLatencyMs: StateFlow<Long?> = _lastLatencyMs.asStateFlow()

    private val toolDeclarations = listOf(
        FunctionDeclaration(
            name = "sendWhatsAppMessage",
            description = "Open a specific person's WhatsApp chat, write the complete message text, and automatically send it when WhatsApp Auto-Send is enabled (or leave it ready if disabled). ALWAYS call this immediately whenever the user asks to message, text, or send something on WhatsApp—never call openWhatsApp instead.",
            parameters = mapOf(
                "recipient" to Schema.string("Contact name (e.g. Rahul, Mom, Ammi) or phone number. Empty string only if no recipient was named."),
                "message" to Schema.string("The complete message text to send in WhatsApp, in the exact language or style requested.")
            )
        ),
        FunctionDeclaration(
            name = "sendSmsMessage",
            description = "Automatically send an SMS text message to a contact or phone number directly via Android SMS (or open Messages if permission isn't granted yet).",
            parameters = mapOf(
                "recipient" to Schema.string("Contact name or phone number."),
                "message" to Schema.string("The complete SMS text to send.")
            )
        ),
        FunctionDeclaration(
            name = "openWhatsApp",
            description = "ONLY open the main WhatsApp app screen when the user does NOT ask to message anyone (e.g. just 'WhatsApp kholo'). Use sendWhatsAppMessage when messaging someone.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "openApp",
            description = "Launch ANY installed Android app by name (e.g., YouTube, WhatsApp, Instagram, Facebook, Telegram, Spotify, Maps, Chrome, Gmail, Camera, Settings, Phone, Messages, Play Store, Paytm, PhonePe, Google Pay, Amazon, Flipkart, Truecaller, or any installed app). ALWAYS call this immediately when the user asks to open or launch an app.",
            parameters = mapOf(
                "appName" to Schema.string("Name of the app to open, e.g. YouTube, Instagram, Settings, Camera, Spotify, WhatsApp.")
            )
        ),
        FunctionDeclaration(
            name = "openUrl",
            description = "Open a safe HTTPS website URL in the browser.",
            parameters = mapOf(
                "url" to Schema.string("Valid website URL, e.g. https://wikipedia.org")
            )
        ),
        FunctionDeclaration(
            name = "makeCall",
            description = "Immediately place a phone call to a specific phone number directly (or open dialer if Call permission hasn't been granted yet).",
            parameters = mapOf(
                "phoneNumber" to Schema.string("Phone number digits (optionally with leading + country code).")
            )
        ),
        FunctionDeclaration(
            name = "callContact",
            description = "Look up a person in the user's Android contacts by name (e.g. Mom, Mummy, Papa, Dad, Rahul) and immediately place the phone call directly when one match is found.",
            parameters = mapOf(
                "contactName" to Schema.string("Name of the contact to call.")
            )
        ),
        FunctionDeclaration(
            name = "saveMemory",
            description = "Save important user details, name, preferences, reminders/tasks, or personal context to persistent long-term memory so Arushi always remembers across app restarts.",
            parameters = mapOf(
                "key" to Schema.string("Short snake_case memory key (e.g. user_name, user_city, favorite_drink, reminder_gym)."),
                "category" to Schema.string("One of: profile, preference, task, fact."),
                "value" to Schema.string("Clear concise value to remember.")
            )
        ),
        FunctionDeclaration(
            name = "setExpression",
            description = "Change Arushi's live facial expression on screen to match her current emotion.",
            parameters = mapOf(
                "emotion" to Schema.string("Must be one of: neutral, happy, shy, angry, teasing.")
            )
        ),
        FunctionDeclaration(
            name = "update_avatar",
            description = "Generate a new portrait look/outfit for Arushi while keeping her facial identity consistent. Call whenever the user asks to change her look, outfit, hairstyle, or vibe.",
            parameters = mapOf(
                "style_prompt" to Schema.string("Detailed outfit, hairstyle, lighting, and vibe description."),
                "mood" to Schema.string("One of: normal, happy, shy, angry, teasing.")
            )
        )
    )

    private fun createFirebaseLiveModel(systemPrompt: String, voiceName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice(voiceName))
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            tools = listOf(Tool.functionDeclarations(toolDeclarations)),
            systemInstruction = content { text(systemPrompt) }
        )

    private fun buildMoodAndPersonaPrompt(baseHydratedPrompt: String): String {
        val moodDirection = when (_emotion.value) {
            ArushiEmotion.HAPPY -> "Current active vocal mood: PLAYFUL & BUBBLY — sound upbeat, cheerful, lightly laughing, warm and teasing!"
            ArushiEmotion.SHY -> "Current active vocal mood: SHY & BLUSHING — sound sweet, softly flustered, endearing, gentle hesitation!"
            ArushiEmotion.ANGRY -> "Current active vocal mood: FEISTY / PLAYFULLY ANGRY — sound dramatically annoyed, pouting, sassy and teasing!"
            ArushiEmotion.TEASING -> "Current active vocal mood: WITTY & TEASING — sound cheeky, playful, charming, and amused!"
            ArushiEmotion.NORMAL -> "Current active vocal mood: NATURAL & WARM — sound effortless, caring, expressive, and best-friend casual."
        }
        return "$baseHydratedPrompt\n\nActive Companion Identity: $currentAvatarDisplayName\nSelected Voice Character: $currentVoiceName\n$moodDirection"
    }

    suspend fun startSession(useForegroundService: Boolean = true) {
        if (sessionActive || _assistantState.value == AssistantState.CONNECTING) {
            logger.log("LIVE_SESSION", "Live session already active or connecting")
            return
        }

        _errorMessage.value = null
        _requiresApiKey.value = false

        val userApiKey = apiKeyRepository.getApiKey().trim()
        val hasFirebaseConfig = FirebaseApp.getApps(context).isNotEmpty()

        if (userApiKey.isEmpty() && !hasFirebaseConfig) {
            logger.log("LIVE_SESSION", "Gemini API key required before starting Live voice session")
            _requiresApiKey.value = true
            _assistantState.value = AssistantState.IDLE
            return
        }

        _assistantState.value = AssistantState.CONNECTING
        userTurnBuffer.clear()
        arushiIsReplying = false
        blockedLogCounter = 0

        val voiceProfile = voiceProfileRepository.getVoiceProfile()
        lastKnownVoiceProfile = voiceProfile
        if (voiceProfile != null && voiceProfile.enabled) {
            val gate = RealtimeVoiceGate(voiceProfile)
            activeVoiceGate = gate
            _voiceGateState.value = gate.initialSnapshot()
            val threshPct = (com.example.audio.VoiceprintEngine.effectiveThreshold(voiceProfile) * 100).toInt()
            logger.log(
                "VOICE_LOCK",
                "Crowd Shield active (strictness=${voiceProfile.strictness.name}, threshold=$threshPct%, requireConfirm=${voiceProfile.requireStartConfirmation})"
            )
        } else {
            activeVoiceGate = null
            _voiceGateState.value = VoiceGateSnapshot(
                hasProfile = voiceProfile != null,
                lockEnabled = false,
                mode = VoiceGateMode.UNPROTECTED
            )
        }

        val customization = apiKeyRepository.getCustomization()
        currentVoiceName = customization.selectedVoiceName
        currentAvatarDisplayName = if (customization.selectedAvatarId == com.example.data.AvatarCatalog.CUSTOM_PHOTO_ID) {
            "Arushi"
        } else {
            com.example.data.AvatarCatalog.findById(customization.selectedAvatarId).name
        }

        _currentSessionId.value = memoryRepository.startNewSession()
        inStandbyMode = false
        audioEngine.setHalfDuplexPaused(false)
        val hydratedPrompt = buildMoodAndPersonaPrompt(
            memoryRepository.buildDynamicSystemPrompt(ARUSHI_SYSTEM_PROMPT_TEXT)
        )

        try {
            WhatsAppAutoSendCoordinator.onAutoSent = { recipient ->
                logger.log("TOOL_EXEC", "WhatsApp message auto-sent to $recipient")
                val autoSentResult = DeviceActionResult(
                    success = true,
                    toolName = "sendWhatsAppMessage",
                    summary = "WhatsApp auto-sent to $recipient",
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(true))
                        put("autoSent", JsonPrimitive(true))
                        put("recipient", JsonPrimitive(recipient))
                    }
                )
                _lastAction.value = autoSentResult
                memoryRepository.recordDeviceActionEvent(autoSentResult.toolName, autoSentResult.summary)
            }
            ArushiVoiceForegroundService.onStopRequested = {
                scope.launch {
                    stopSessionInternal(AssistantState.IDLE)
                }
            }
            audioEngine.prepareOutputSystem(ArushiAudioEngine.DEFAULT_OUTPUT_SAMPLE_RATE)

            if (userApiKey.isNotEmpty()) {
                startDirectApiKeySession(userApiKey, hydratedPrompt, currentVoiceName)
                if (useForegroundService) {
                    ArushiVoiceForegroundService.start(context, "$currentAvatarDisplayName • Listening in background")
                }
            } else {
                logger.log("LIVE_SESSION", "Connecting via Firebase AI Logic ($currentAvatarDisplayName, $LIVE_MODEL_NAME, voice=$currentVoiceName)")
                val session = createFirebaseLiveModel(hydratedPrompt, currentVoiceName).connect()
                activeSession = session
                sessionActive = true
                logger.log("LIVE_SESSION", "Gemini Live session connected successfully")

                if (useForegroundService) {
                    ArushiVoiceForegroundService.start(context, "$currentAvatarDisplayName • Active in background")
                }
                observePlaybackState()
                startReceivingMessages(session)

                _assistantState.value = AssistantState.LISTENING
                resetSilenceStandbyTimer()
                startStreamingMicrophone(session)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.log("LIVE_SESSION", "Failed to start Gemini Live session", isError = true, throwable = e)
            ArushiVoiceForegroundService.stop(context)
            sessionActive = false
            activeSession = null
            directClient?.close()
            directClient = null
            _errorMessage.value = formatFriendlyConnectionError(e)
            _assistantState.value = AssistantState.ERROR
        }
    }

    private suspend fun startDirectApiKeySession(
        apiKey: String,
        hydratedSystemPrompt: String,
        voiceName: String
    ) {
        val client = DirectGeminiLiveClient(logger)
        directClient = client

        val listener = object : DirectGeminiLiveListener {
            override fun onSetupComplete(modelName: String) {
                logger.log("LIVE_SESSION", "Direct Gemini Live connected ($currentAvatarDisplayName, $modelName, voice=$voiceName)")
            }

            override fun onInterrupted() {
                if (!sessionActive) return
                logger.log("LIVE_RX", "Interruption signal received -> clearing output audio queue")
                cancelReplyWatchdog()
                audioEngine.interruptAndClear()
                arushiIsReplying = false
                awaitingFirstReplyAudio = false
                activeVoiceGate?.resetBurstBuffers()
                memoryRepository.finalizeCurrentTurn()
                if (sessionActive) {
                    inStandbyMode = false
                    audioEngine.setHalfDuplexPaused(false)
                    _assistantState.value = AssistantState.LISTENING
                    resetSilenceStandbyTimer()
                }
            }

            override fun onInputTranscription(text: String) {
                if (!sessionActive) return
                handleIncomingUserTranscript(text)
            }

            override fun onOutputTranscription(text: String) {
                if (!sessionActive) return
                handleIncomingArushiTranscript(text)
            }

            override fun onAudioChunk(pcmBytes: ByteArray, mimeType: String) {
                if (!sessionActive) return
                if (mimeType.startsWith("audio/", ignoreCase = true) && pcmBytes.isNotEmpty()) {
                    cancelReplyWatchdog()
                    recordFirstReplyLatencyIfAwaiting("voice")
                    audioEngine.enqueuePcmChunk(pcmBytes, mimeType, label = "gemini_audio")
                }
            }

            override fun onTextOutput(text: String) {
                logger.log("LIVE_RX_TEXT", "Text part: $text")
            }

            override fun onTurnComplete(turnComplete: Boolean, generationComplete: Boolean) {
                logger.log("LIVE_RX", "Turn flags: turnComplete=$turnComplete, generationComplete=$generationComplete")
                if (turnComplete) {
                    cancelReplyWatchdog()
                    arushiIsReplying = false
                    awaitingFirstReplyAudio = false
                    userTurnBuffer.clear()
                    memoryRepository.finalizeCurrentTurn()
                    if (sessionActive && !audioEngine.isPlayingAudio.value && _assistantState.value == AssistantState.SPEAKING) {
                        scheduleResumeMicAfterSpeech()
                    }
                }
            }

            override fun onToolCalls(calls: List<DirectFunctionCall>) {
                if (!sessionActive) return
                logger.log("LIVE_TOOL", "Received ${calls.size} tool call(s)")
                // Run tool execution off the OkHttp reader thread so incoming audio/frames never stall
                scope.launch {
                    val responses = calls.map { call ->
                        val payload = executeToolByName(call.name, call.args)
                        DirectFunctionResponse(id = call.id, name = call.name, response = payload)
                    }
                    if (sessionActive && !client.sendToolResponses(responses)) {
                        logger.log("LIVE_TOOL", "Failed sending tool responses over WebSocket", isError = true)
                    }
                }
            }

            override fun onToolCallsCancelled(ids: List<String>) {
                logger.log("LIVE_TOOL", "Tool call cancelled by server: $ids")
            }

            override fun onSessionClosed(errorMessage: String?) {
                if (!sessionActive) return
                scope.launch {
                    if (!errorMessage.isNullOrBlank()) {
                        _errorMessage.value = formatFriendlyErrorString(errorMessage)
                        stopSessionInternal(AssistantState.ERROR)
                    } else {
                        stopSessionInternal(AssistantState.IDLE)
                    }
                }
            }
        }

        val connectedModel = client.connect(
            apiKey = apiKey,
            systemPrompt = hydratedSystemPrompt,
            voiceName = voiceName,
            listener = listener
        )
        sessionActive = true
        logger.log("LIVE_SESSION", "Direct Gemini Live WebSocket active ($connectedModel)")

        observePlaybackState()
        _assistantState.value = AssistantState.LISTENING
        resetSilenceStandbyTimer()
        startStreamingMicrophoneToDirectClient(client)
    }

    fun updateCustomization(
        prefs: com.example.data.CompanionCustomizationPrefs,
        reconnectIfVoiceChanged: Boolean = true
    ) {
        val prevVoice = currentVoiceName
        currentVoiceName = prefs.selectedVoiceName
        currentAvatarDisplayName = if (prefs.selectedAvatarId == com.example.data.AvatarCatalog.CUSTOM_PHOTO_ID) {
            "Arushi"
        } else {
            com.example.data.AvatarCatalog.findById(prefs.selectedAvatarId).name
        }
        if (reconnectIfVoiceChanged && sessionActive && prevVoice != prefs.selectedVoiceName) {
            logger.log("LIVE_SESSION", "Voice changed ($prevVoice -> ${prefs.selectedVoiceName}); reconnecting live session")
            scope.launch {
                stopSessionInternal(AssistantState.IDLE)
                startSession()
            }
        }
    }

    fun resumeSessionId(sessionId: String) {
        val resolved = memoryRepository.resumeSession(sessionId)
        _currentSessionId.value = resolved
        logger.log("SESSION", "Resumed conversation session -> $resolved")
    }

    /**
     * Immediately halts Arushi's current speech playback, unpauses the mic, and returns
     * to active LISTENING with a fresh 12-second silence timer (Tap-to-Interrupt / Resume).
     */
    fun interruptAndListen() {
        if (!sessionActive) return
        resumeMicJob?.cancel()
        resumeMicJob = null
        cancelReplyWatchdog()
        audioEngine.interruptAndClear()
        arushiIsReplying = false
        awaitingFirstReplyAudio = false
        inStandbyMode = false
        userTurnBuffer.clear()
        activeVoiceGate?.resetBurstBuffers()
        memoryRepository.finalizeCurrentTurn()
        audioEngine.setMicrophoneMuted(false)
        audioEngine.setHalfDuplexPaused(false)
        _assistantState.value = AssistantState.LISTENING
        resetSilenceStandbyTimer()
        logger.log("HALF_DUPLEX", "User tapped to interrupt/resume -> mic open & listening")
    }

    private fun pauseMicForThinkingOrSpeaking() {
        resumeMicJob?.cancel()
        resumeMicJob = null
        silenceStandbyJob?.cancel()
        silenceStandbyJob = null
        audioEngine.setHalfDuplexPaused(true)
    }

    private fun scheduleResumeMicAfterSpeech() {
        resumeMicJob?.cancel()
        resumeMicJob = scope.launch {
            delay(POST_SPEECH_RESUME_DELAY_MS)
            if (!sessionActive || inStandbyMode) return@launch
            if (audioEngine.isPlayingAudio.value || arushiIsReplying || awaitingFirstReplyAudio) {
                return@launch
            }
            audioEngine.setHalfDuplexPaused(false)
            _assistantState.value = AssistantState.LISTENING
            resetSilenceStandbyTimer()
            logger.log("HALF_DUPLEX", "Speech ended + ${POST_SPEECH_RESUME_DELAY_MS}ms -> mic resumed")
        }
    }

    private fun resetSilenceStandbyTimer() {
        silenceStandbyJob?.cancel()
        if (!sessionActive || inStandbyMode) return
        silenceStandbyJob = scope.launch {
            delay(SILENCE_STANDBY_TIMEOUT_MS)
            if (!sessionActive) return@launch
            val isSpeakingOrThinking = arushiIsReplying || awaitingFirstReplyAudio ||
                audioEngine.isPlayingAudio.value || _assistantState.value == AssistantState.SPEAKING
            if (isSpeakingOrThinking) return@launch
            inStandbyMode = true
            audioEngine.setHalfDuplexPaused(true)
            _assistantState.value = AssistantState.STANDBY
            logger.log("STANDBY", "No valid speech for ${SILENCE_STANDBY_TIMEOUT_MS / 1000}s -> auto-standby")
        }
    }

    private fun markTurnStartForLatency() {
        turnStartLatencyMs = android.os.SystemClock.elapsedRealtime()
        awaitingFirstReplyAudio = true
        pauseMicForThinkingOrSpeaking()
        replyWatchdogJob?.cancel()
        replyWatchdogJob = scope.launch {
            delay(9_000L)
            if (sessionActive && (awaitingFirstReplyAudio || arushiIsReplying)) {
                awaitingFirstReplyAudio = false
                if (!audioEngine.isPlayingAudio.value) {
                    arushiIsReplying = false
                    userTurnBuffer.clear()
                    activeVoiceGate?.resetBurstBuffers()
                    if (_assistantState.value == AssistantState.SPEAKING) {
                        scheduleResumeMicAfterSpeech()
                    } else if (!inStandbyMode) {
                        audioEngine.setHalfDuplexPaused(false)
                        resetSilenceStandbyTimer()
                    }
                    logger.log("WATCHDOG", "No reply arrived within 9s -> reset turn state to prevent hang", isError = false)
                }
            }
        }
    }

    private fun cancelReplyWatchdog() {
        replyWatchdogJob?.cancel()
        replyWatchdogJob = null
    }

    private fun recordFirstReplyLatencyIfAwaiting(channel: String) {
        if (!awaitingFirstReplyAudio || turnStartLatencyMs <= 0L) return
        awaitingFirstReplyAudio = false
        cancelReplyWatchdog()
        val elapsed = (android.os.SystemClock.elapsedRealtime() - turnStartLatencyMs).coerceAtLeast(1L)
        _lastLatencyMs.value = elapsed
        logger.log("LATENCY", "First $channel reply arrived in ${elapsed}ms")
    }

    fun updateActiveVoiceProfile(profile: VoiceProfile?) {
        lastKnownVoiceProfile = profile
        if (profile != null && profile.enabled) {
            val gate = RealtimeVoiceGate(profile)
            activeVoiceGate = if (sessionActive) gate else null
            _voiceGateState.value = gate.initialSnapshot()
        } else {
            activeVoiceGate = null
            _voiceGateState.value = VoiceGateSnapshot(
                hasProfile = profile != null,
                lockEnabled = false,
                mode = VoiceGateMode.UNPROTECTED
            )
        }
    }

    private suspend fun processAndForwardMicChunk(
        pcmBytes: ByteArray,
        chunkIndex: Long,
        sendPcm: suspend (ByteArray) -> Boolean
    ): Boolean {
        val arushiBusyReplying = arushiIsReplying || awaitingFirstReplyAudio ||
            audioEngine.isPlayingAudio.value || _assistantState.value == AssistantState.SPEAKING
        if (inStandbyMode || arushiBusyReplying) {
            return true
        }

        val gate = activeVoiceGate
        if (gate == null) {
            if (audioEngine.micLevel.value >= 0.14f) {
                resetSilenceStandbyTimer()
            }
            val ok = sendPcm(pcmBytes)
            if (ok && (chunkIndex == 0L || chunkIndex % 40L == 0L)) {
                logger.log("LIVE_TX", "User audio chunk #$chunkIndex sent (${pcmBytes.size}B, audio/pcm;rate=16000)")
            }
            return ok
        }

        val (decision, snapshot) = gate.processChunk(pcmBytes, false)
        _voiceGateState.value = snapshot

        return when (decision) {
            is VoiceGateDecision.ForwardAudio -> {
                resetSilenceStandbyTimer()
                if (decision.justConfirmedOwner) {
                    logger.log(
                        "VOICE_LOCK",
                        "Owner voice CONFIRMED (score=${"%.2f".format(snapshot.lastScore)}) -> streaming unlocked"
                    )
                }
                var allOk = true
                for (chunk in decision.chunks) {
                    if (!sendPcm(chunk)) {
                        allOk = false
                        break
                    }
                }
                if (allOk && (chunkIndex == 0L || chunkIndex % 40L == 0L)) {
                    logger.log(
                        "LIVE_TX",
                        "Verified owner audio forwarded (score=${"%.2f".format(snapshot.lastScore)}, chunks=${decision.chunks.size})"
                    )
                }
                allOk
            }
            is VoiceGateDecision.FlushTurnSilence -> {
                markTurnStartForLatency()
                logger.log(
                    "VOICE_LOCK",
                    "Owner turn ended -> flushing clean silence (${decision.silenceChunks.size} chunks) for reliable reply"
                )
                var allOk = true
                for (silence in decision.silenceChunks) {
                    if (!sendPcm(silence)) {
                        allOk = false
                        break
                    }
                }
                allOk
            }
            VoiceGateDecision.DropChunk -> {
                if (snapshot.mode == VoiceGateMode.BLOCKED_OTHER_SPEAKER) {
                    if (blockedLogCounter % 12 == 0) {
                        logger.log(
                            "VOICE_LOCK",
                            "Blocked other voice/crowd chatter (score=${"%.2f".format(snapshot.lastScore)})"
                        )
                    }
                    blockedLogCounter++
                }
                true
            }
        }
    }

    private fun startStreamingMicrophoneToDirectClient(client: DirectGeminiLiveClient) {
        var sentCount = 0L
        audioEngine.startMicrophoneCapture { pcmBytes ->
            if (!sessionActive) return@startMicrophoneCapture
            try {
                processAndForwardMicChunk(pcmBytes, sentCount) { chunk ->
                    client.sendAudioPcm16k(chunk)
                }
                sentCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log("LIVE_TX", "Failed sending audio chunk over WebSocket", isError = true, throwable = e)
            }
        }
    }

    private fun formatFriendlyConnectionError(e: Exception): String {
        return formatFriendlyErrorString(e.localizedMessage.orEmpty())
    }

    private fun formatFriendlyErrorString(raw: String): String {
        val lower = raw.lowercase()
        return when {
            "api key" in lower || "api_key" in lower || "permission_denied" in lower || "403" in lower || "401" in lower ->
                "Invalid or unauthorized Gemini API key. Tap the key button to update your Gemini API key."
            raw.isBlank() -> "Failed to connect to Gemini Live."
            else -> raw
        }
    }

    fun clearError() {
        _errorMessage.value = null
        _requiresApiKey.value = false
        if (_assistantState.value == AssistantState.ERROR) {
            _assistantState.value = AssistantState.IDLE
        }
    }

    private fun observePlaybackState() {
        playbackObserverJob?.cancel()
        playbackObserverJob = scope.launch {
            audioEngine.isPlayingAudio.collectLatest { playing ->
                if (playing) {
                    pauseMicForThinkingOrSpeaking()
                    if (_assistantState.value != AssistantState.SPEAKING &&
                        _assistantState.value != AssistantState.CONNECTING
                    ) {
                        _assistantState.value = AssistantState.SPEAKING
                        logger.log("STATE", "Assistant state -> SPEAKING (mic paused)")
                    }
                } else if (_assistantState.value == AssistantState.SPEAKING) {
                    if (sessionActive && !inStandbyMode) {
                        scheduleResumeMicAfterSpeech()
                    } else if (!sessionActive) {
                        _assistantState.value = AssistantState.IDLE
                    }
                }
            }
        }
    }

    private fun startStreamingMicrophone(session: LiveSession) {
        var sentCount = 0L
        audioEngine.startMicrophoneCapture { pcmBytes ->
            if (!sessionActive) return@startMicrophoneCapture
            try {
                processAndForwardMicChunk(pcmBytes, sentCount) { chunk ->
                    session.sendAudioRealtime(InlineData(chunk, "audio/pcm;rate=16000"))
                    true
                }
                sentCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log("LIVE_TX", "Failed sending audio chunk to LiveSession", isError = true, throwable = e)
            }
        }
    }

    private fun startReceivingMessages(session: LiveSession) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            try {
                session.receive().collect { message ->
                    when (message) {
                        is LiveServerSetupComplete -> {
                            logger.log("LIVE_RX", "LiveServerSetupComplete received")
                            if (_assistantState.value == AssistantState.CONNECTING) {
                                _assistantState.value = AssistantState.LISTENING
                            }
                        }

                        is LiveServerContent -> {
                            handleServerContent(message)
                        }

                        is LiveServerToolCall -> {
                            handleToolCall(session, message)
                        }

                        is LiveServerToolCallCancellation -> {
                            logger.log("LIVE_TOOL", "Tool call cancelled by server: ${message.functionIds}")
                        }

                        is LiveServerGoAway -> {
                            logger.log("LIVE_SESSION", "Server going away soon (timeLeft=${message.timeLeft})")
                        }

                        is LiveSessionResumptionUpdate -> {
                            logger.log("LIVE_SESSION", "Session resumption update (resumable=${message.resumable})")
                        }

                        else -> {
                            logger.log("LIVE_RX", "Received LiveServerMessage: ${message::class.simpleName}")
                        }
                    }
                }
                logger.log("LIVE_SESSION", "Gemini Live receive flow ended")
                if (sessionActive) {
                    stopSessionInternal(AssistantState.IDLE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log("LIVE_RX", "Gemini Live receive stream error", isError = true, throwable = e)
                if (sessionActive) {
                    _errorMessage.value = e.localizedMessage ?: "Live voice connection interrupted."
                    stopSessionInternal(AssistantState.ERROR)
                }
            }
        }
    }

    private fun handleIncomingUserTranscript(rawText: String) {
        val chunk = rawText.trim()
        // Ignore empty or tiny non-word noise bursts (< 2 alphanumeric chars)
        val meaningfulChars = chunk.count { it.isLetterOrDigit() }
        if (chunk.length < 2 || meaningfulChars < 2) {
            return
        }
        // Strictly ignore transcripts while half-duplex paused (Arushi thinking/speaking/standby)
        if (arushiIsReplying || awaitingFirstReplyAudio || audioEngine.isPlayingAudio.value || inStandbyMode) {
            return
        }
        resetSilenceStandbyTimer()
        synchronized(userTurnBuffer) {
            val current = userTurnBuffer.toString()
            val merged = when {
                current.isEmpty() -> chunk
                chunk.startsWith(current, ignoreCase = true) -> chunk
                current.endsWith(chunk, ignoreCase = true) -> current
                else -> "$current $chunk"
            }
            userTurnBuffer.setLength(0)
            userTurnBuffer.append(merged)
            _transcript.value = _transcript.value.copy(userHeard = merged, arushiSaid = "")
            inferEmotionFromCue(merged, isUserInput = true)
            memoryRepository.recordUserUtterance(merged)
            logger.log("TRANSCRIPT_IN", "User: $merged")
        }
    }

    private fun handleIncomingArushiTranscript(rawText: String) {
        if (rawText.isBlank()) return
        arushiIsReplying = true
        pauseMicForThinkingOrSpeaking()
        val current = _transcript.value.arushiSaid
        val updated = if (current.isBlank()) rawText else "$current$rawText"
        _transcript.value = _transcript.value.copy(arushiSaid = updated)
        inferEmotionFromCue(updated, isUserInput = false)
        memoryRepository.recordArushiResponse(
            fullText = updated,
            emotionName = _emotion.value.name.lowercase()
        )
    }

    private fun handleServerContent(contentMsg: LiveServerContent) {
        if (!sessionActive) return
        if (contentMsg.interrupted) {
            logger.log("LIVE_RX", "Gemini interruption signal received -> clearing output audio queue")
            cancelReplyWatchdog()
            audioEngine.interruptAndClear()
            arushiIsReplying = false
            awaitingFirstReplyAudio = false
            activeVoiceGate?.resetBurstBuffers()
            memoryRepository.finalizeCurrentTurn()
            if (sessionActive) {
                inStandbyMode = false
                audioEngine.setHalfDuplexPaused(false)
                _assistantState.value = AssistantState.LISTENING
                resetSilenceStandbyTimer()
            }
            return
        }

        contentMsg.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { heard ->
            handleIncomingUserTranscript(heard)
        }

        contentMsg.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { spoken ->
            handleIncomingArushiTranscript(spoken)
        }

        val parts = contentMsg.content?.parts.orEmpty()
        for (part in parts) {
            when (part) {
                is InlineDataPart -> {
                    val mime = part.mimeType
                    val bytes = part.inlineData
                    if (mime.startsWith("audio/", ignoreCase = true) && bytes.isNotEmpty()) {
                        cancelReplyWatchdog()
                        recordFirstReplyLatencyIfAwaiting("voice")
                        audioEngine.enqueuePcmChunk(bytes, mime, label = "gemini_audio")
                    }
                }

                is TextPart -> {
                    if (part.text.isNotBlank()) {
                        logger.log("LIVE_RX_TEXT", "Text part: ${part.text}")
                    }
                }

                else -> {
                    logger.log("LIVE_RX", "Unhandled part type: ${part::class.simpleName}")
                }
            }
        }

        if (contentMsg.turnComplete || contentMsg.generationComplete) {
            logger.log(
                "LIVE_RX",
                "Turn flags: turnComplete=${contentMsg.turnComplete}, generationComplete=${contentMsg.generationComplete}"
            )
            if (contentMsg.turnComplete) {
                cancelReplyWatchdog()
                arushiIsReplying = false
                awaitingFirstReplyAudio = false
                userTurnBuffer.clear()
                memoryRepository.finalizeCurrentTurn()
                if (sessionActive && !audioEngine.isPlayingAudio.value && _assistantState.value == AssistantState.SPEAKING) {
                    scheduleResumeMicAfterSpeech()
                }
            }
        }
    }

    private suspend fun handleToolCall(session: LiveSession, toolCall: LiveServerToolCall) {
        logger.log("LIVE_TOOL", "Received ${toolCall.functionCalls.size} tool call(s)")
        val responses = toolCall.functionCalls.map { call ->
            executeFunctionCall(call)
        }
        try {
            session.sendFunctionResponse(responses)
            logger.log("LIVE_TOOL", "Sent ${responses.size} tool response(s) back to Gemini Live")
        } catch (e: Exception) {
            logger.log("LIVE_TOOL", "Failed sending function response", isError = true, throwable = e)
        }
    }

    private fun executeFunctionCall(call: FunctionCallPart): FunctionResponsePart {
        val payload = executeToolByName(call.name, call.args)
        return FunctionResponsePart(
            name = call.name,
            response = payload,
            id = call.id
        )
    }

    private fun executeToolByName(
        toolName: String,
        args: Map<String, kotlinx.serialization.json.JsonElement>
    ): kotlinx.serialization.json.JsonObject {
        logger.log("LIVE_TOOL", "Invoking tool '$toolName' with args=$args")
        if (toolName == "setExpression") {
            val rawEmotion = args["emotion"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().lowercase()
            val mapped = when (rawEmotion) {
                "shy", "blush", "blushing", "embarrassed" -> ArushiEmotion.SHY
                "angry", "mad", "annoyed", "furious" -> ArushiEmotion.ANGRY
                "happy", "excited", "laughing" -> ArushiEmotion.HAPPY
                "teasing", "sassy", "playful" -> ArushiEmotion.TEASING
                else -> ArushiEmotion.NORMAL
            }
            _emotion.value = mapped
            logger.log("EMOTION", "Gemini Live set expression -> ${mapped.name}")
            return buildJsonObject {
                put("success", JsonPrimitive(true))
                put("emotion", JsonPrimitive(mapped.name.lowercase()))
            }
        }

        if (toolName == "update_avatar") {
            val stylePrompt = args["style_prompt"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            val mood = args["mood"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().ifBlank { "normal" }
            val callback = onUpdateAvatarRequested
            return if (callback != null) {
                callback(stylePrompt, mood)
            } else {
                buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive("Avatar wardrobe is only available in the full Arushi app."))
                }
            }
        }

        if (toolName == "saveMemory") {
            val key = args["key"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val category = args["category"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "fact" }
            val value = args["value"]?.jsonPrimitive?.contentOrNull.orEmpty()
            scope.launch {
                memoryRepository.saveMemoryFact(key, category, value)
            }
            logger.log("MEMORY", "Saved memory [$category] $key = $value")
            return buildJsonObject {
                put("success", JsonPrimitive(true))
                put("key", JsonPrimitive(key))
                put("value", JsonPrimitive(value))
                put("message", JsonPrimitive("Saved to long-term memory."))
            }
        }

        val result: DeviceActionResult = when (toolName) {
            "sendWhatsAppMessage" -> {
                val recipient = args["recipient"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val message = args["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.sendWhatsAppMessage(recipient, message)
            }
            "sendSmsMessage" -> {
                val recipient = args["recipient"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val message = args["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.sendSmsMessage(recipient, message)
            }
            "openWhatsApp" -> deviceActions.openWhatsApp()
            "openApp" -> {
                val appName = args["appName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.openApp(appName)
            }
            "openUrl" -> {
                val url = args["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.openUrl(url)
            }
            "makeCall" -> {
                val number = args["phoneNumber"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.makeCall(number)
            }
            "callContact" -> {
                val contactName = args["contactName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.callContact(contactName)
            }
            else -> DeviceActionResult(
                success = false,
                toolName = toolName,
                summary = "Unknown tool: $toolName",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive("Unknown tool '$toolName'."))
                }
            )
        }
        _lastAction.value = result
        if (result.success) {
            memoryRepository.recordDeviceActionEvent(result.toolName, result.summary)
        }
        return result.payload
    }

    fun resumePendingContactAction() {
        val result = deviceActions.resumePendingContactAction() ?: return
        _lastAction.value = result
        if (result.success) {
            memoryRepository.recordDeviceActionEvent(result.toolName, result.summary)
        }
    }

    fun resumePendingCallAction(permissionGranted: Boolean) {
        val result = deviceActions.resumePendingCallAction(permissionGranted) ?: return
        _lastAction.value = result
        if (result.success) {
            memoryRepository.recordDeviceActionEvent(result.toolName, result.summary)
        }
    }

    fun resumePendingSmsAction(permissionGranted: Boolean) {
        val result = deviceActions.resumePendingSmsAction(permissionGranted) ?: return
        _lastAction.value = result
        if (result.success) {
            memoryRepository.recordDeviceActionEvent(result.toolName, result.summary)
        }
    }

    fun setEmotionManually(emotion: ArushiEmotion, reactInVoiceIfLive: Boolean = false) {
        _emotion.value = emotion
        logger.log("EMOTION", "Expression set -> ${emotion.name}")
        if (reactInVoiceIfLive && sessionActive && !arushiIsReplying) {
            val cue = when (emotion) {
                ArushiEmotion.HAPPY -> "(Playful mode on! Speak in a super bubbly, teasing, cheerful voice with a quick playful laugh and react to me.)"
                ArushiEmotion.SHY -> "(Shy blushing mode on! Respond softly with cute flustered shyness in your voice.)"
                ArushiEmotion.ANGRY -> "(Playfully angry mode on! Give a cute dramatic pouty scolding in your voice!)"
                ArushiEmotion.TEASING -> "(Teasing mode on! Say one witty, cheeky, playful line in voice.)"
                ArushiEmotion.NORMAL -> "(Natural caring best-friend mode on! Say a quick warm natural hello.)"
            }
            scope.launch {
                sendQuickVoiceHintPrompt(cue)
            }
        }
    }

    private fun inferEmotionFromCue(text: String, isUserInput: Boolean) {
        val lower = text.lowercase()
        val angryCues = listOf(
            "gussa", "ghussa", "angry", "annoyed", "naraaz", "naraz", "katti",
            "tameez", "badtameez", "bakwas", "bekaar", "shut up", "hatt", "bewakoof",
            "pagal", "irritate", "chup", "gussa ho", "गुस्सा", "नाराज़", "बकवास", "बेकार"
        )
        val shyCues = listOf(
            "blush", "shy", "sharma", "sharam", "cute", "beautiful", "gorgeous", "pyaari",
            "pyari", "tareef", "hayee", "awww", "flirt", "crush", "sweet", "sundar",
            "शर्मा", "शरम", "प्यारी", "सुंदर", "blushing"
        )
        val happyCues = listOf("haha", "hehe", "lol", "joke", "mazaa", "maza", "awesome", "yay")

        val detected = when {
            angryCues.any { it in lower } -> ArushiEmotion.ANGRY
            shyCues.any { it in lower } -> ArushiEmotion.SHY
            !isUserInput && happyCues.any { it in lower } -> ArushiEmotion.HAPPY
            else -> null
        }
        if (detected != null && detected != _emotion.value) {
            _emotion.value = detected
            logger.log("EMOTION", "Auto-detected expression -> ${detected.name}")
        }
    }

    suspend fun sendQuickVoiceHintPrompt(text: String) {
        if (!sessionActive) {
            logger.log("LIVE_TX", "Cannot send quick prompt: Live session is not connected")
            return
        }
        try {
            markTurnStartForLatency()
            logger.log("LIVE_TX", "Sending prompt to active Live session: $text")
            if (!text.startsWith("(")) {
                _transcript.value = _transcript.value.copy(userHeard = text, arushiSaid = "")
                memoryRepository.recordUserUtterance(text)
            }
            val direct = directClient
            val firebaseSession = activeSession
            when {
                direct != null -> direct.sendTextPrompt(text)
                firebaseSession != null -> firebaseSession.send(text)
                else -> logger.log("LIVE_TX", "No active Live transport found")
            }
        } catch (e: Exception) {
            logger.log("LIVE_TX", "Failed sending prompt to Live session", isError = true, throwable = e)
        }
    }

    fun sendLiveCameraFrame(jpegBytes: ByteArray): Boolean {
        if (!sessionActive || jpegBytes.isEmpty()) return false
        val direct = directClient
        val firebaseSession = activeSession
        return when {
            direct != null -> direct.sendVideoFrame(jpegBytes)
            firebaseSession != null -> {
                scope.launch {
                    runCatching {
                        firebaseSession.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
                    }
                }
                true
            }
            else -> false
        }
    }

    suspend fun showAttachmentToArushi(
        attachment: ArushiAttachment,
        customQuestion: String? = null
    ) {
        if (!sessionActive) {
            logger.log("LIVE_MEDIA", "Cannot send attachment: Live session is not connected")
            return
        }
        val kindLabel = when (attachment.kind) {
            AttachmentKind.PDF -> "PDF document (${attachment.analyzedPages} of ${attachment.totalPages} page(s))"
            AttachmentKind.IMAGE -> "photo / screenshot / image"
        }
        val prompt = if (!customQuestion.isNullOrBlank()) {
            "Regarding the $kindLabel '${attachment.displayName}' I just shared: $customQuestion"
        } else {
            "I just uploaded and showed you this $kindLabel named '${attachment.displayName}'. " +
                "Please look carefully at everything inside it (all text, numbers, UI, objects, errors, or details), " +
                "understand it completely, and explain to me in a natural conversational voice what this is and everything important inside it."
        }

        try {
            val totalKb = attachment.pageImages.sumOf { it.size } / 1024
            logger.log(
                "LIVE_MEDIA",
                "Sending ${attachment.kind.name} '${attachment.displayName}' (${attachment.pageImages.size} frame(s), ${totalKb}KB) to Gemini Live"
            )
            _transcript.value = _transcript.value.copy(
                userHeard = "Shared ${attachment.displayName}",
                arushiSaid = ""
            )
            memoryRepository.recordAttachmentEvent(attachment.displayName, kindLabel)

            val direct = directClient
            val firebaseSession = activeSession
            when {
                direct != null -> direct.sendVisualDocument(attachment.pageImages, prompt)
                firebaseSession != null -> {
                    attachment.pageImages.forEach { imageBytes ->
                        firebaseSession.sendVideoRealtime(InlineData(imageBytes, "image/jpeg"))
                    }
                    firebaseSession.sendTextRealtime(prompt)
                }
                else -> logger.log("LIVE_MEDIA", "No active Live transport found")
            }
        } catch (e: Exception) {
            logger.log("LIVE_MEDIA", "Failed sending attachment to Gemini Live", isError = true, throwable = e)
        }
    }

    suspend fun sendTypedChatMessage(
        text: String,
        attachment: ArushiAttachment? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() && attachment == null) return

        if (sessionActive) {
            if (attachment != null) {
                showAttachmentToArushi(attachment, cleanText.ifBlank { null })
            } else {
                sendQuickVoiceHintPrompt(cleanText)
            }
            return
        }

        val userApiKey = apiKeyRepository.getApiKey().trim()
        val hasFirebaseConfig = FirebaseApp.getApps(context).isNotEmpty()
        if (userApiKey.isEmpty() && !hasFirebaseConfig) {
            _requiresApiKey.value = true
            return
        }

        val promptLabel = cleanText.ifBlank { "Analyze the attached ${attachment?.kind?.name?.lowercase() ?: "file"} in full detail." }
        _isSendingText.value = true
        _errorMessage.value = null
        _transcript.value = LiveTranscriptSnapshot(userHeard = promptLabel, arushiSaid = "")
        memoryRepository.recordUserUtterance(promptLabel)
        if (attachment != null) {
            memoryRepository.recordAttachmentEvent(attachment.displayName, attachment.kind.name)
        }

        try {
            val reqStart = android.os.SystemClock.elapsedRealtime()
            val hydratedPrompt = buildMoodAndPersonaPrompt(
                memoryRepository.buildDynamicSystemPrompt(ARUSHI_SYSTEM_PROMPT_TEXT)
            )
            val reply = if (userApiKey.isNotEmpty()) {
                textAssistantClient.generateReplyWithTools(
                    apiKey = userApiKey,
                    systemPrompt = hydratedPrompt,
                    userText = promptLabel,
                    attachment = attachment,
                    onExecuteTool = { name, args -> executeToolByName(name, args) }
                )
            } else {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel("gemini-2.5-flash")
                val resp = model.generateContent(
                    content {
                        text("$hydratedPrompt\n\nUser: $promptLabel")
                    }
                )
                resp.text?.trim().orEmpty().ifBlank { "Done." }
            }

            val elapsed = (android.os.SystemClock.elapsedRealtime() - reqStart).coerceAtLeast(1L)
            _lastLatencyMs.value = elapsed
            logger.log("LATENCY", "Text reply received in ${elapsed}ms")
            inferEmotionFromCue(reply, isUserInput = false)
            _transcript.value = LiveTranscriptSnapshot(userHeard = promptLabel, arushiSaid = reply)
            memoryRepository.recordArushiResponse(reply, _emotion.value.name.lowercase())
            memoryRepository.finalizeCurrentTurn()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.log("CHAT_API", "Failed text reply", isError = true, throwable = e)
            _errorMessage.value = formatFriendlyConnectionError(e)
        } finally {
            _isSendingText.value = false
        }
    }

    suspend fun stopSession() {
        stopSessionInternal(AssistantState.IDLE)
    }

    fun appendInCharacterSystemMessage(replyText: String, emotion: ArushiEmotion? = null) {
        val cleaned = replyText.trim()
        if (cleaned.isEmpty()) return
        if (emotion != null) {
            _emotion.value = emotion
        }
        _transcript.value = _transcript.value.copy(arushiSaid = cleaned)
        memoryRepository.recordArushiResponse(cleaned, _emotion.value.name.lowercase())
        memoryRepository.finalizeCurrentTurn()
    }

    private suspend fun stopSessionInternal(nextState: AssistantState) {
        sessionActive = false
        arushiIsReplying = false
        awaitingFirstReplyAudio = false
        inStandbyMode = false
        resumeMicJob?.cancel()
        resumeMicJob = null
        silenceStandbyJob?.cancel()
        silenceStandbyJob = null
        cancelReplyWatchdog()
        activeVoiceGate = null
        val profile = lastKnownVoiceProfile
        _voiceGateState.value = VoiceGateSnapshot(
            hasProfile = profile != null,
            lockEnabled = profile?.enabled == true,
            mode = if (profile?.enabled == true) VoiceGateMode.AWAITING_CONFIRMATION else VoiceGateMode.UNPROTECTED
        )
        userTurnBuffer.clear()
        memoryRepository.finalizeCurrentTurn()
        ArushiVoiceForegroundService.stop(context)
        audioEngine.setHalfDuplexPaused(false)
        audioEngine.setMicrophoneMuted(false)
        audioEngine.stopMicrophoneCapture()
        audioEngine.interruptAndClear()
        receiveJob?.cancel()
        receiveJob = null

        directClient?.close()
        directClient = null

        val sessionToClose = activeSession
        activeSession = null
        if (sessionToClose != null) {
            try {
                sessionToClose.close()
                logger.log("LIVE_SESSION", "Gemini Live session closed cleanly")
            } catch (e: Exception) {
                logger.log("LIVE_SESSION", "Error closing Gemini Live session", isError = true, throwable = e)
            }
        }
        _assistantState.value = nextState
    }

    fun release() {
        sessionActive = false
        arushiIsReplying = false
        awaitingFirstReplyAudio = false
        inStandbyMode = false
        resumeMicJob?.cancel()
        silenceStandbyJob?.cancel()
        cancelReplyWatchdog()
        activeVoiceGate = null
        userTurnBuffer.clear()
        memoryRepository.finalizeCurrentTurn()
        ArushiVoiceForegroundService.onStopRequested = null
        WhatsAppAutoSendCoordinator.onAutoSent = null
        WhatsAppAutoSendCoordinator.disarm()
        ArushiVoiceForegroundService.stop(context)
        receiveJob?.cancel()
        playbackObserverJob?.cancel()
        directClient?.close()
        directClient = null
        audioEngine.release()
    }
}
