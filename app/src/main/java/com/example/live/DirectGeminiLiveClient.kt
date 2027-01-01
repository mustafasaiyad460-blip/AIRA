package com.example.live

import android.util.Base64
import com.example.audio.PipelineLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class DirectFunctionCall(
    val id: String?,
    val name: String,
    val args: JsonObject
)

data class DirectFunctionResponse(
    val id: String?,
    val name: String,
    val response: JsonObject
)

interface DirectGeminiLiveListener {
    fun onSetupComplete(modelName: String)
    fun onInterrupted()
    fun onInputTranscription(text: String)
    fun onOutputTranscription(text: String)
    fun onAudioChunk(pcmBytes: ByteArray, mimeType: String)
    fun onTextOutput(text: String)
    fun onTurnComplete(turnComplete: Boolean, generationComplete: Boolean)
    fun onToolCalls(calls: List<DirectFunctionCall>)
    fun onToolCallsCancelled(ids: List<String>)
    fun onSessionClosed(errorMessage: String?)
}

class DirectGeminiLiveClient(
    private val logger: PipelineLogger
) {
    companion object {
        private const val BASE_WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private val CANDIDATE_MODELS = listOf(
            "gemini-3.1-flash-live-preview",
            "gemini-2.5-flash-native-audio-preview-12-2025"
        )
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeWebSocket: WebSocket? = null

    @Volatile
    private var activeModelName: String = CANDIDATE_MODELS.first()

    private val isOpenAndReady = AtomicBoolean(false)
    private val manuallyClosed = AtomicBoolean(false)

    suspend fun connect(
        apiKey: String,
        systemPrompt: String,
        voiceName: String = "Zephyr",
        listener: DirectGeminiLiveListener
    ): String {
        val trimmedKey = apiKey.trim()
        require(trimmedKey.isNotEmpty()) { "Gemini API key is empty." }

        manuallyClosed.set(false)
        var lastError: Throwable? = null

        for ((index, modelName) in CANDIDATE_MODELS.withIndex()) {
            try {
                logger.log("LIVE_WS", "Connecting direct Gemini Live WebSocket ($modelName, voice=$voiceName)")
                try {
                    connectSingleModel(
                        apiKey = trimmedKey,
                        modelName = modelName,
                        systemPrompt = systemPrompt,
                        voiceName = voiceName,
                        includeLowLatencyTuning = true,
                        listener = listener
                    )
                } catch (tuningErr: Exception) {
                    val tuningMsg = tuningErr.message.orEmpty()
                    val isConfigReject = !manuallyClosed.get() && (
                        tuningMsg.contains("realtimeInputConfig", ignoreCase = true) ||
                            tuningMsg.contains("automaticActivityDetection", ignoreCase = true) ||
                            tuningMsg.contains("INVALID_ARGUMENT", ignoreCase = true) ||
                            tuningMsg.contains("Unknown name", ignoreCase = true)
                        )
                    if (!isConfigReject) throw tuningErr
                    logger.log("LIVE_WS", "Retrying $modelName setup with standard Live config")
                    connectSingleModel(
                        apiKey = trimmedKey,
                        modelName = modelName,
                        systemPrompt = systemPrompt,
                        voiceName = voiceName,
                        includeLowLatencyTuning = false,
                        listener = listener
                    )
                }
                return modelName
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                val isAuthError = msg.contains("API key", ignoreCase = true) ||
                    msg.contains("API_KEY", ignoreCase = true) ||
                    msg.contains("401") ||
                    msg.contains("403") ||
                    msg.contains("PERMISSION_DENIED", ignoreCase = true)
                if (isAuthError || index == CANDIDATE_MODELS.lastIndex) {
                    throw e
                }
                logger.log("LIVE_WS", "Model $modelName setup failed ($msg); trying fallback model")
            }
        }
        throw lastError ?: IllegalStateException("Failed to connect to Gemini Live WebSocket.")
    }

    private suspend fun connectSingleModel(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        voiceName: String,
        includeLowLatencyTuning: Boolean,
        listener: DirectGeminiLiveListener
    ) {
        activeModelName = modelName
        isOpenAndReady.set(false)

        val setupDeferred = CompletableDeferred<Unit>()
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val request = Request.Builder()
            .url("$BASE_WS_URL?key=$encodedKey")
            .build()

        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                logger.log("LIVE_WS", "WebSocket opened (HTTP ${response.code}); sending setup for $modelName")
                val setupPayload = buildSetupPayload(modelName, systemPrompt, voiceName, includeLowLatencyTuning)
                webSocket.send(setupPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleRawFrame(text, setupDeferred, listener)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleRawFrame(bytes.utf8(), setupDeferred, listener)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                logger.log("LIVE_WS", "WebSocket closing (code=$code, reason=$reason)")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val wasReady = isOpenAndReady.getAndSet(false)
                activeWebSocket = null
                val detail = reason.ifBlank { "Connection closed (code=$code)" }
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(IllegalStateException(detail))
                } else if (wasReady && !manuallyClosed.get()) {
                    listener.onSessionClosed(if (code == 1000) null else detail)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val wasReady = isOpenAndReady.getAndSet(false)
                activeWebSocket = null
                val httpDetail = response?.let { "HTTP ${it.code} ${it.message}".trim() }
                val message = listOfNotNull(httpDetail, t.localizedMessage).joinToString(" — ")
                    .ifBlank { "WebSocket connection failed" }
                logger.log("LIVE_WS", "WebSocket failure: $message", isError = true)
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(IllegalStateException(message, t))
                } else if (wasReady && !manuallyClosed.get()) {
                    listener.onSessionClosed(message)
                }
            }
        })

        activeWebSocket = ws
        try {
            withTimeout(7_000L) {
                setupDeferred.await()
            }
        } catch (e: Exception) {
            isOpenAndReady.set(false)
            runCatching { ws.cancel() }
            if (activeWebSocket === ws) {
                activeWebSocket = null
            }
            throw e
        }
    }

    private fun handleRawFrame(
        rawJson: String,
        setupDeferred: CompletableDeferred<Unit>,
        listener: DirectGeminiLiveListener
    ) {
        try {
            val root = json.parseToJsonElement(rawJson).jsonObject

            if ("error" in root) {
                val errObj = root["error"]?.jsonObject
                val errMsg = errObj?.get("message")?.jsonPrimitive?.contentOrNull
                    ?: root["error"].toString()
                logger.log("LIVE_WS", "Server error frame: $errMsg", isError = true)
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(IllegalStateException(errMsg))
                } else {
                    listener.onSessionClosed(errMsg)
                }
                return
            }

            if ("setupComplete" in root) {
                isOpenAndReady.set(true)
                logger.log("LIVE_WS", "Direct Gemini Live setupComplete received ($activeModelName)")
                if (!setupDeferred.isCompleted) {
                    setupDeferred.complete(Unit)
                }
                listener.onSetupComplete(activeModelName)
            }

            root["serverContent"]?.jsonObject?.let { sc ->
                if (sc["interrupted"]?.jsonPrimitive?.booleanOrNull == true) {
                    listener.onInterrupted()
                    return@let
                }

                sc["inputTranscription"]?.jsonObject
                    ?.get("text")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { listener.onInputTranscription(it) }

                sc["outputTranscription"]?.jsonObject
                    ?.get("text")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { listener.onOutputTranscription(it) }

                val parts = sc["modelTurn"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                for (partEl in parts) {
                    val partObj = partEl as? JsonObject ?: continue
                    val inlineData = partObj["inlineData"] as? JsonObject
                    if (inlineData != null) {
                        val mimeType = inlineData["mimeType"]?.jsonPrimitive?.contentOrNull
                            ?: "audio/pcm;rate=24000"
                        val base64 = inlineData["data"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (base64.isNotEmpty()) {
                            val pcm = Base64.decode(base64, Base64.DEFAULT)
                            if (pcm.isNotEmpty()) {
                                listener.onAudioChunk(pcm, mimeType)
                            }
                        }
                    }
                    partObj["text"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?.let { listener.onTextOutput(it) }
                }

                val turnComplete = sc["turnComplete"]?.jsonPrimitive?.booleanOrNull ?: false
                val genComplete = sc["generationComplete"]?.jsonPrimitive?.booleanOrNull ?: false
                if (turnComplete || genComplete) {
                    listener.onTurnComplete(turnComplete, genComplete)
                }
            }

            root["toolCall"]?.jsonObject?.let { tc ->
                val rawCalls = tc["functionCalls"]?.jsonArray.orEmpty()
                val calls = rawCalls.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull
                    val args = obj["args"] as? JsonObject ?: JsonObject(emptyMap())
                    DirectFunctionCall(id = id, name = name, args = args)
                }
                if (calls.isNotEmpty()) {
                    listener.onToolCalls(calls)
                }
            }

            root["toolCallCancellation"]?.jsonObject?.let { cancelObj ->
                val ids = cancelObj["ids"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    .orEmpty()
                listener.onToolCallsCancelled(ids)
            }

            root["goAway"]?.jsonObject?.let { goAway ->
                val timeLeft = goAway["timeLeft"]?.jsonPrimitive?.contentOrNull.orEmpty()
                logger.log("LIVE_WS", "Server goAway notice (timeLeft=$timeLeft)")
            }
        } catch (e: Exception) {
            logger.log("LIVE_WS", "Failed parsing server WebSocket frame", isError = true, throwable = e)
        }
    }

    fun sendAudioPcm16k(pcmBytes: ByteArray): Boolean {
        val ws = activeWebSocket ?: return false
        if (!isOpenAndReady.get()) return false
        // Guard against slow network backlog causing delayed/stalled voice turns
        if (ws.queueSize() > 262_144L) return false

        val encoded = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
        val payload = if (activeModelName.contains("3.1")) {
            buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("audio", buildJsonObject {
                        put("mimeType", JsonPrimitive("audio/pcm;rate=16000"))
                        put("data", JsonPrimitive(encoded))
                    })
                })
            }
        } else {
            buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("mediaChunks", buildJsonArray {
                        add(buildJsonObject {
                            put("mimeType", JsonPrimitive("audio/pcm;rate=16000"))
                            put("data", JsonPrimitive(encoded))
                        })
                    })
                })
            }
        }
        return ws.send(payload.toString())
    }

    fun sendTextPrompt(text: String): Boolean {
        val ws = activeWebSocket ?: return false
        if (!isOpenAndReady.get()) return false

        val payload = if (activeModelName.contains("3.1")) {
            buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("text", JsonPrimitive(text))
                })
            }
        } else {
            buildJsonObject {
                put("clientContent", buildJsonObject {
                    put("turns", buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("parts", buildJsonArray {
                                add(buildJsonObject {
                                    put("text", JsonPrimitive(text))
                                })
                            })
                        })
                    })
                    put("turnComplete", JsonPrimitive(true))
                })
            }
        }
        return ws.send(payload.toString())
    }

    fun sendVisualDocument(pageImages: List<ByteArray>, promptText: String): Boolean {
        val ws = activeWebSocket ?: return false
        if (!isOpenAndReady.get() || pageImages.isEmpty()) return false

        return if (activeModelName.contains("3.1")) {
            var allSent = true
            pageImages.forEach { imageBytes ->
                val encoded = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                val framePayload = buildJsonObject {
                    put("realtimeInput", buildJsonObject {
                        put("video", buildJsonObject {
                            put("mimeType", JsonPrimitive("image/jpeg"))
                            put("data", JsonPrimitive(encoded))
                        })
                    })
                }
                if (!ws.send(framePayload.toString())) {
                    allSent = false
                }
            }
            val textPayload = buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("text", JsonPrimitive(promptText))
                })
            }
            allSent && ws.send(textPayload.toString())
        } else {
            val payload = buildJsonObject {
                put("clientContent", buildJsonObject {
                    put("turns", buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("parts", buildJsonArray {
                                pageImages.forEach { imageBytes ->
                                    val encoded = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                                    add(buildJsonObject {
                                        put("inlineData", buildJsonObject {
                                            put("mimeType", JsonPrimitive("image/jpeg"))
                                            put("data", JsonPrimitive(encoded))
                                        })
                                    })
                                }
                                add(buildJsonObject {
                                    put("text", JsonPrimitive(promptText))
                                })
                            })
                        })
                    })
                    put("turnComplete", JsonPrimitive(true))
                })
            }
            ws.send(payload.toString())
        }
    }

    fun sendVideoFrame(jpegBytes: ByteArray): Boolean {
        val ws = activeWebSocket ?: return false
        if (!isOpenAndReady.get() || jpegBytes.isEmpty()) return false

        val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payload = if (activeModelName.contains("3.1")) {
            buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("video", buildJsonObject {
                        put("mimeType", JsonPrimitive("image/jpeg"))
                        put("data", JsonPrimitive(encoded))
                    })
                })
            }
        } else {
            buildJsonObject {
                put("realtimeInput", buildJsonObject {
                    put("mediaChunks", buildJsonArray {
                        add(buildJsonObject {
                            put("mimeType", JsonPrimitive("image/jpeg"))
                            put("data", JsonPrimitive(encoded))
                        })
                    })
                })
            }
        }
        return ws.send(payload.toString())
    }

    fun sendToolResponses(responses: List<DirectFunctionResponse>): Boolean {
        val ws = activeWebSocket ?: return false
        if (!isOpenAndReady.get()) return false

        val payload = buildJsonObject {
            put("toolResponse", buildJsonObject {
                put("functionResponses", buildJsonArray {
                    responses.forEach { resp ->
                        add(buildJsonObject {
                            resp.id?.let { put("id", JsonPrimitive(it)) }
                            put("name", JsonPrimitive(resp.name))
                            put("response", resp.response)
                        })
                    }
                })
            })
        }
        return ws.send(payload.toString())
    }

    fun close() {
        manuallyClosed.set(true)
        isOpenAndReady.set(false)
        val ws = activeWebSocket
        activeWebSocket = null
        runCatching { ws?.close(1000, "Session ended by user") }
    }

    private fun buildSetupPayload(
        modelName: String,
        systemPrompt: String,
        voiceName: String,
        includeLowLatencyTuning: Boolean
    ): String {
        val payload = buildJsonObject {
            put("setup", buildJsonObject {
                put("model", JsonPrimitive("models/$modelName"))
                put("generationConfig", buildJsonObject {
                    put("temperature", JsonPrimitive(1.0))
                    put("responseModalities", buildJsonArray {
                        add(JsonPrimitive("AUDIO"))
                    })
                    put("speechConfig", buildJsonObject {
                        put("voiceConfig", buildJsonObject {
                            put("prebuiltVoiceConfig", buildJsonObject {
                                put("voiceName", JsonPrimitive(voiceName))
                            })
                        })
                    })
                })
                if (includeLowLatencyTuning) {
                    put("realtimeInputConfig", buildJsonObject {
                        put("automaticActivityDetection", buildJsonObject {
                            put("disabled", JsonPrimitive(false))
                            put("startOfSpeechSensitivity", JsonPrimitive("START_SENSITIVITY_LOW"))
                            put("endOfSpeechSensitivity", JsonPrimitive("END_SENSITIVITY_HIGH"))
                            put("prefixPaddingMs", JsonPrimitive(150))
                            put("silenceDurationMs", JsonPrimitive(550))
                        })
                    })
                }
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", JsonPrimitive(systemPrompt))
                        })
                    })
                })
                put("inputAudioTranscription", JsonObject(emptyMap()))
                put("outputAudioTranscription", JsonObject(emptyMap()))
                put("tools", buildJsonArray {
                    add(buildJsonObject {
                        put("functionDeclarations", buildToolDeclarationsJson())
                    })
                })
            })
        }
        return payload.toString()
    }

    private fun buildToolDeclarationsJson(): JsonArray {
        fun decl(
            name: String,
            description: String,
            params: Map<String, String> = emptyMap()
        ): JsonElement = buildJsonObject {
            put("name", JsonPrimitive(name))
            put("description", JsonPrimitive(description))
            if (params.isNotEmpty()) {
                put("parameters", buildJsonObject {
                    put("type", JsonPrimitive("OBJECT"))
                    put("properties", buildJsonObject {
                        params.forEach { (paramName, paramDesc) ->
                            put(paramName, buildJsonObject {
                                put("type", JsonPrimitive("STRING"))
                                put("description", JsonPrimitive(paramDesc))
                            })
                        }
                    })
                    put("required", buildJsonArray {
                        params.keys.forEach { add(JsonPrimitive(it)) }
                    })
                })
            }
        }

        return buildJsonArray {
            add(
                decl(
                    name = "sendWhatsAppMessage",
                    description = "Open a specific person's WhatsApp chat, write the complete message text, and automatically send it when WhatsApp Auto-Send is enabled (or leave it ready if disabled). ALWAYS call this immediately whenever the user asks to message, text, or send something on WhatsApp—never call openWhatsApp instead.",
                    params = mapOf(
                        "recipient" to "Contact name (e.g. Rahul, Mom, Ammi) or phone number. Leave empty only if the user didn't name a recipient.",
                        "message" to "The complete message text to send in WhatsApp, in the exact language or style the user requested."
                    )
                )
            )
            add(
                decl(
                    name = "sendSmsMessage",
                    description = "Automatically send an SMS text message to a contact or phone number directly via Android SMS (or open Messages if permission isn't granted yet).",
                    params = mapOf(
                        "recipient" to "Contact name or phone number.",
                        "message" to "The complete SMS text to send."
                    )
                )
            )
            add(
                decl(
                    name = "openWhatsApp",
                    description = "ONLY open the main WhatsApp app screen when the user does NOT ask to message anyone (e.g. just 'WhatsApp kholo'). If the user wants to message or write to someone, use sendWhatsAppMessage instead."
                )
            )
            add(
                decl(
                    name = "openApp",
                    description = "Launch ANY installed Android app by name (e.g., YouTube, WhatsApp, Instagram, Facebook, Telegram, Spotify, Maps, Chrome, Gmail, Camera, Settings, Phone, Messages, Play Store, Paytm, PhonePe, Google Pay, Amazon, Flipkart, Truecaller, or any app installed on the user's phone). ALWAYS call this immediately whenever the user asks to open/launch/start an app in Hindi, Hinglish, or English.",
                    params = mapOf("appName" to "Name of the app to open, e.g. YouTube, Instagram, Settings, Camera, Spotify, WhatsApp.")
                )
            )
            add(
                decl(
                    name = "openUrl",
                    description = "Open a safe HTTPS website URL in the browser.",
                    params = mapOf("url" to "Valid website URL, e.g. https://wikipedia.org")
                )
            )
            add(
                decl(
                    name = "makeCall",
                    description = "Immediately place a phone call to a specific phone number directly (or open dialer if Call permission hasn't been granted yet).",
                    params = mapOf("phoneNumber" to "Phone number digits (optionally with leading + country code).")
                )
            )
            add(
                decl(
                    name = "callContact",
                    description = "Look up a person in the user's Android contacts by name (e.g. Mom, Mummy, Papa, Dad, Rahul) and immediately place the phone call directly when one match is found.",
                    params = mapOf("contactName" to "Name of the contact to call.")
                )
            )
            add(
                decl(
                    name = "saveMemory",
                    description = "Save important user details, name, preferences, reminders/tasks, or personal context to persistent long-term memory so Arushi always remembers across app restarts.",
                    params = mapOf(
                        "key" to "Short snake_case memory key (e.g. user_name, user_city, favorite_drink, reminder_gym).",
                        "category" to "One of: profile, preference, task, fact.",
                        "value" to "Clear concise value to remember."
                    )
                )
            )
            add(
                decl(
                    name = "setExpression",
                    description = "Change Arushi's live facial expression on screen to match her current emotion.",
                    params = mapOf("emotion" to "Must be one of: neutral, happy, shy, angry, teasing.")
                )
            )
            add(
                decl(
                    name = "update_avatar",
                    description = "Generate a new portrait look/outfit for Arushi while keeping her exact facial identity consistent. Call whenever the user asks to change her outfit, look, hairstyle, or vibe (e.g., 'switch to a cozy hoodie' or 'neon cyberpunk look'). Reply naturally in character right away (e.g. 'Give me a second to change!') while generation runs in the background.",
                    params = mapOf(
                        "style_prompt" to "Detailed outfit, hairstyle, lighting, and vibe description.",
                        "mood" to "One of: normal, happy, shy, angry, teasing."
                    )
                )
            )
        }
    }
}
