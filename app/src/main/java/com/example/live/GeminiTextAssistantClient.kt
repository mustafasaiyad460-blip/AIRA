package com.example.live

import android.util.Base64
import com.example.audio.PipelineLogger
import com.example.media.ArushiAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class GeminiTextAssistantClient(
    private val logger: PipelineLogger
) {
    companion object {
        private const val MODEL_NAME = "gemini-2.5-flash"
        private const val BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun generateReplyWithTools(
        apiKey: String,
        systemPrompt: String,
        userText: String,
        attachment: ArushiAttachment? = null,
        onExecuteTool: (name: String, args: JsonObject) -> JsonObject
    ): String = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        require(cleanedKey.isNotEmpty()) { "Gemini API key is required." }

        val userParts = buildJsonArray {
            attachment?.pageImages?.forEach { jpegBytes ->
                val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                add(buildJsonObject {
                    put("inline_data", buildJsonObject {
                        put("mime_type", JsonPrimitive("image/jpeg"))
                        put("data", JsonPrimitive(encoded))
                    })
                })
            }
            add(buildJsonObject {
                put("text", JsonPrimitive(userText))
            })
        }

        val conversationContents = mutableListOf<JsonElement>(
            buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("parts", userParts)
            }
        )

        val encodedKey = URLEncoder.encode(cleanedKey, "UTF-8")
        val url = "$BASE_URL?key=$encodedKey"

        repeat(3) {
            val requestBodyJson = buildJsonObject {
                put("system_instruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", JsonPrimitive(systemPrompt))
                        })
                    })
                })
                put("contents", JsonArray(conversationContents))
                put("generationConfig", buildJsonObject {
                    put("temperature", JsonPrimitive(0.95))
                    put("thinkingConfig", buildJsonObject {
                        put("thinkingBudget", JsonPrimitive(0))
                    })
                })
                put("tools", buildJsonArray {
                    add(buildJsonObject {
                        put("function_declarations", buildToolDeclarationsJson())
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url(url)
                .post(requestBodyJson.toRequestBody(JSON_MEDIA))
                .build()

            val rawResponse = okHttpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        json.parseToJsonElement(bodyStr).jsonObject["error"]
                            ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull() ?: "Gemini HTTP ${resp.code}"
                    logger.log("CHAT_API", "Gemini text error: $errMsg", isError = true)
                    throw IllegalStateException(errMsg)
                }
                bodyStr
            }

            val root = json.parseToJsonElement(rawResponse).jsonObject
            val candidateContent = root["candidates"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?: return@withContext "I got an empty response. Please try again."

            conversationContents.add(candidateContent)

            val parts = candidateContent["parts"]?.jsonArray.orEmpty()
            val functionCalls = parts.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val fc = obj["functionCall"] as? JsonObject ?: return@mapNotNull null
                val name = fc["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val args = fc["args"] as? JsonObject ?: JsonObject(emptyMap())
                name to args
            }

            if (functionCalls.isEmpty()) {
                val replyText = parts.mapNotNull { el ->
                    (el as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                }.joinToString("\n").trim()
                return@withContext replyText.ifBlank { "Done." }
            }

            val responseParts = buildJsonArray {
                functionCalls.forEach { (name, args) ->
                    val toolPayload = onExecuteTool(name, args)
                    add(buildJsonObject {
                        put("function_response", buildJsonObject {
                            put("name", JsonPrimitive(name))
                            put("response", toolPayload)
                        })
                    })
                }
            }
            conversationContents.add(
                buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("parts", responseParts)
                }
            )
        }

        "Executed your request."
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
                    description = "Open a specific person's WhatsApp chat, write the message text, and auto-send when enabled.",
                    params = mapOf(
                        "recipient" to "Contact name or phone number.",
                        "message" to "Complete message text."
                    )
                )
            )
            add(
                decl(
                    name = "sendSmsMessage",
                    description = "Automatically send an SMS text message to a contact or phone number.",
                    params = mapOf(
                        "recipient" to "Contact name or phone number.",
                        "message" to "Complete SMS text."
                    )
                )
            )
            add(
                decl(
                    name = "openWhatsApp",
                    description = "Open WhatsApp home screen when not messaging someone."
                )
            )
            add(
                decl(
                    name = "openApp",
                    description = "Launch any installed Android app by name (YouTube, Instagram, WhatsApp, Settings, Spotify, Chrome, Camera, etc.).",
                    params = mapOf("appName" to "Name of app to open.")
                )
            )
            add(
                decl(
                    name = "openUrl",
                    description = "Open a safe HTTPS URL in browser.",
                    params = mapOf("url" to "Website URL.")
                )
            )
            add(
                decl(
                    name = "makeCall",
                    description = "Immediately place a phone call to a phone number.",
                    params = mapOf("phoneNumber" to "Phone number digits.")
                )
            )
            add(
                decl(
                    name = "callContact",
                    description = "Look up a contact by name and immediately place a phone call.",
                    params = mapOf("contactName" to "Contact name.")
                )
            )
            add(
                decl(
                    name = "saveMemory",
                    description = "Save user details, preferences, reminders, or tasks to persistent memory.",
                    params = mapOf(
                        "key" to "Short snake_case memory key.",
                        "category" to "One of: profile, preference, task, fact.",
                        "value" to "Value or task to remember."
                    )
                )
            )
            add(
                decl(
                    name = "setExpression",
                    description = "Change Arushi's live facial expression on screen to match her current emotion.",
                    params = mapOf("emotion" to "One of: neutral, happy, shy, angry, teasing.")
                )
            )
            add(
                decl(
                    name = "update_avatar",
                    description = "Generate a new portrait look/outfit for Arushi while keeping her facial identity consistent. Call whenever the user asks to change her look, outfit, hairstyle, or vibe (e.g., 'switch to a cozy hoodie' or 'neon cyberpunk look'). Reply warmly in character (e.g. 'Give me a second to change!') while it generates asynchronously.",
                    params = mapOf(
                        "style_prompt" to "Detailed outfit, hairstyle, lighting, and vibe description (e.g. cozy pastel oversized hoodie in a warm dimly lit room).",
                        "mood" to "One of: normal, happy, shy, angry, teasing."
                    )
                )
            )
        }
    }
}
