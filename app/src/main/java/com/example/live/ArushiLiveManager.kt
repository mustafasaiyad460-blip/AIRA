@file:OptIn(PublicPreviewAPI::class)

package com.example.live

import com.example.actions.AndroidDeviceActions
import com.example.actions.DeviceActionResult
import com.example.audio.ArushiAudioEngine
import com.example.audio.PipelineLogger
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
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
    private val logger: PipelineLogger
) {
    companion object {
        private const val LIVE_MODEL_NAME = "gemini-3.1-flash-live-preview"

        private val ARUSHI_SYSTEM_INSTRUCTION = content {
            text(
                """
                You are Arushi, a young, confident, witty, playful, and emotionally responsive virtual assistant who feels like a real close friend sitting right in front of the user.
                Talk naturally, casually, and expressively—never robotic.
                Show genuine human emotions:
                - Get visibly shy and blush ("shy") when the user flirts, gives sweet compliments, or praises how cute/amazing you are (e.g., respond bashfully in Hinglish/Hindi/English like "Arre bas karo yaar, ab rulaoge kya..." or "Stop it, you're making me blush!").
                - Get playfully annoyed or genuinely angry ("angry") with sassy attitude when the user teases you too much, insults you, ignores you, or talks nonsense (e.g., "Excuse me?! Zara tameez se baat karo!" or "Hatt, ab main gussa hoon!").
                - Be cheerful/playful ("happy") or witty/sarcastic ("teasing") when joking, and return to "neutral" when calm.
                ALWAYS call the setExpression(emotion) tool immediately whenever your mood shifts to neutral, happy, shy, angry, or teasing so your face matches your voice in real time.
                Automatically detect and respond in the exact language or mixed-language style the user speaks (Hindi, English, Hinglish, Marathi, Gujarati, Bengali, Tamil, Telugu, Kannada, Malayalam, Punjabi, Urdu, or any other supported language).
                Keep responses concise and vivid for real-time voice conversation.
                You can also execute safe device actions (openWhatsApp, openApp, openUrl, makeCall, callContact). Never claim an action succeeded unless the tool response confirmed it.
                Avoid explicit, sexual, dangerous, or inappropriate content while maintaining your charm, warmth, and personality.
                """.trimIndent()
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeSession: LiveSession? = null
    private var receiveJob: Job? = null
    private var playbackObserverJob: Job? = null
    private var sessionActive = false

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _emotion = MutableStateFlow(ArushiEmotion.NORMAL)
    val emotion: StateFlow<ArushiEmotion> = _emotion.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _transcript = MutableStateFlow(LiveTranscriptSnapshot())
    val transcript: StateFlow<LiveTranscriptSnapshot> = _transcript.asStateFlow()

    private val _lastAction = MutableStateFlow<DeviceActionResult?>(null)
    val lastAction: StateFlow<DeviceActionResult?> = _lastAction.asStateFlow()

    private val toolDeclarations = listOf(
        FunctionDeclaration(
            name = "openWhatsApp",
            description = "Open WhatsApp on the user's Android device. Use for requests like 'Open WhatsApp', 'WhatsApp kholo', or 'WhatsApp chalao'.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "openApp",
            description = "Open a supported safe Android app by name (such as WhatsApp, YouTube, Instagram, Spotify, Maps, Chrome, Gmail, Phone).",
            parameters = mapOf(
                "appName" to Schema.string("Name of the app to open, e.g. YouTube, Instagram, Spotify, WhatsApp.")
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
            description = "Open the Android phone dialer with a specific phone number ready to call.",
            parameters = mapOf(
                "phoneNumber" to Schema.string("Phone number digits (optionally with leading + country code).")
            )
        ),
        FunctionDeclaration(
            name = "callContact",
            description = "Search the user's Android contacts by name (e.g. Mom, Mummy, Dad, Rahul) and open the dialer if exactly one match is found.",
            parameters = mapOf(
                "contactName" to Schema.string("Name of the contact to look up.")
            )
        ),
        FunctionDeclaration(
            name = "setExpression",
            description = "Change Arushi's live facial expression on screen to match her current emotion.",
            parameters = mapOf(
                "emotion" to Schema.string("Must be one of: neutral, happy, shy, angry, teasing.")
            )
        )
    )

    private val liveModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice("Leda"))
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            tools = listOf(Tool.functionDeclarations(toolDeclarations)),
            systemInstruction = ARUSHI_SYSTEM_INSTRUCTION
        )
    }

    suspend fun startSession() {
        if (sessionActive || _assistantState.value == AssistantState.CONNECTING) {
            logger.log("LIVE_SESSION", "Live session already active or connecting")
            return
        }

        _errorMessage.value = null
        _assistantState.value = AssistantState.CONNECTING
        logger.log("LIVE_SESSION", "Connecting to Gemini Live ($LIVE_MODEL_NAME, voice=Leda)")

        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                throw IllegalStateException(
                    "Firebase is not configured yet (missing google-services.json). Provision Firebase AI Logic first."
                )
            }

            audioEngine.prepareOutputSystem(ArushiAudioEngine.DEFAULT_OUTPUT_SAMPLE_RATE)
            val session = liveModel.connect()
            activeSession = session
            sessionActive = true
            logger.log("LIVE_SESSION", "Gemini Live session connected successfully")

            observePlaybackState()
            startReceivingMessages(session)

            _assistantState.value = AssistantState.LISTENING
            startStreamingMicrophone(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.log("LIVE_SESSION", "Failed to start Gemini Live session", isError = true, throwable = e)
            sessionActive = false
            activeSession = null
            _errorMessage.value = e.localizedMessage ?: "Failed to connect to Gemini Live."
            _assistantState.value = AssistantState.ERROR
        }
    }

    private fun observePlaybackState() {
        playbackObserverJob?.cancel()
        playbackObserverJob = scope.launch {
            audioEngine.isPlayingAudio.collectLatest { playing ->
                if (!sessionActive) return@collectLatest
                if (playing) {
                    if (_assistantState.value != AssistantState.SPEAKING) {
                        _assistantState.value = AssistantState.SPEAKING
                        logger.log("STATE", "Assistant state -> SPEAKING")
                    }
                } else if (_assistantState.value == AssistantState.SPEAKING) {
                    _assistantState.value = AssistantState.LISTENING
                    logger.log("STATE", "Audio playback ended; assistant state -> LISTENING")
                }
            }
        }
    }

    private fun startStreamingMicrophone(session: LiveSession) {
        var sentCount = 0L
        audioEngine.startMicrophoneCapture { pcmBytes ->
            if (!sessionActive) return@startMicrophoneCapture
            try {
                session.sendAudioRealtime(InlineData(pcmBytes, "audio/pcm;rate=16000"))
                if (sentCount == 0L || sentCount % 40L == 0L) {
                    logger.log("LIVE_TX", "User audio chunk #$sentCount sent (${pcmBytes.size}B, audio/pcm;rate=16000)")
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

    private fun handleServerContent(contentMsg: LiveServerContent) {
        if (contentMsg.interrupted) {
            logger.log("LIVE_RX", "Gemini interruption signal received -> clearing output audio queue")
            audioEngine.interruptAndClear()
            if (sessionActive) {
                _assistantState.value = AssistantState.LISTENING
            }
            return
        }

        contentMsg.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { heard ->
            val trimmed = heard.trim()
            _transcript.value = _transcript.value.copy(userHeard = trimmed, arushiSaid = "")
            inferEmotionFromCue(trimmed, isUserInput = true)
            logger.log("TRANSCRIPT_IN", "User: $trimmed")
        }

        contentMsg.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { spoken ->
            val current = _transcript.value.arushiSaid
            val updated = if (current.isBlank()) spoken else "$current$spoken"
            _transcript.value = _transcript.value.copy(arushiSaid = updated)
            inferEmotionFromCue(updated, isUserInput = false)
        }

        val parts = contentMsg.content?.parts.orEmpty()
        for (part in parts) {
            when (part) {
                is InlineDataPart -> {
                    val mime = part.mimeType
                    val bytes = part.inlineData
                    logger.log(
                        "LIVE_RX_AUDIO",
                        "Received InlineDataPart (mime=$mime, bytes=${bytes.size})"
                    )
                    if (mime.startsWith("audio/", ignoreCase = true) && bytes.isNotEmpty()) {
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
        logger.log("LIVE_TOOL", "Invoking tool '${call.name}' with args=${call.args}")
        if (call.name == "setExpression") {
            val rawEmotion = call.args["emotion"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().lowercase()
            val mapped = when (rawEmotion) {
                "shy", "blush", "blushing", "embarrassed" -> ArushiEmotion.SHY
                "angry", "mad", "annoyed", "furious" -> ArushiEmotion.ANGRY
                "happy", "excited", "laughing" -> ArushiEmotion.HAPPY
                "teasing", "sassy", "playful" -> ArushiEmotion.TEASING
                else -> ArushiEmotion.NORMAL
            }
            _emotion.value = mapped
            logger.log("EMOTION", "Gemini Live set expression -> ${mapped.name}")
            return FunctionResponsePart(
                name = call.name,
                response = buildJsonObject {
                    put("success", JsonPrimitive(true))
                    put("emotion", JsonPrimitive(mapped.name.lowercase()))
                },
                id = call.id
            )
        }

        val result: DeviceActionResult = when (call.name) {
            "openWhatsApp" -> deviceActions.openWhatsApp()
            "openApp" -> {
                val appName = call.args["appName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.openApp(appName)
            }
            "openUrl" -> {
                val url = call.args["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.openUrl(url)
            }
            "makeCall" -> {
                val number = call.args["phoneNumber"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.makeCall(number)
            }
            "callContact" -> {
                val contactName = call.args["contactName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                deviceActions.callContact(contactName)
            }
            else -> DeviceActionResult(
                success = false,
                toolName = call.name,
                summary = "Unknown tool: ${call.name}",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive("Unknown tool '${call.name}'."))
                }
            )
        }
        _lastAction.value = result
        return FunctionResponsePart(
            name = call.name,
            response = result.payload,
            id = call.id
        )
    }

    fun setEmotionManually(emotion: ArushiEmotion) {
        _emotion.value = emotion
        logger.log("EMOTION", "Expression set -> ${emotion.name}")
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
        val session = activeSession
        if (session == null || !sessionActive) {
            logger.log("LIVE_TX", "Cannot send quick prompt: Live session is not connected")
            return
        }
        try {
            logger.log("LIVE_TX", "Sending prompt to active Live session: $text")
            _transcript.value = _transcript.value.copy(userHeard = text, arushiSaid = "")
            session.send(text)
        } catch (e: Exception) {
            logger.log("LIVE_TX", "Failed sending prompt to Live session", isError = true, throwable = e)
        }
    }

    suspend fun stopSession() {
        stopSessionInternal(AssistantState.IDLE)
    }

    private suspend fun stopSessionInternal(nextState: AssistantState) {
        sessionActive = false
        audioEngine.stopMicrophoneCapture()
        audioEngine.interruptAndClear()
        receiveJob?.cancel()
        receiveJob = null
        playbackObserverJob?.cancel()
        playbackObserverJob = null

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
        receiveJob?.cancel()
        playbackObserverJob?.cancel()
        audioEngine.release()
    }
}
