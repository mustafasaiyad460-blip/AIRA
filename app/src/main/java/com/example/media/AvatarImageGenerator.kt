package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.R
import com.example.audio.PipelineLogger
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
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
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface AvatarGenerationResult {
    data class Success(val bitmap: Bitmap) : AvatarGenerationResult
    data class SafetyBlocked(val reason: String) : AvatarGenerationResult
    data class Failure(val message: String) : AvatarGenerationResult
}

/**
 * Generates consistent outfit/style variations of Arushi by sending her canonical base portrait
 * together with the user's requested style prompt and mood to Gemini's image-editing model.
 * Uses Firebase AI Logic (`gemini-nano-banana-2.1`) when provisioned, or the user's direct
 * Gemini API key via REST.
 */
class AvatarImageGenerator(
    private val context: Context,
    private val logger: PipelineLogger
) {
    companion object {
        private const val TAG = "AvatarImageGenerator"
        private const val PRIMARY_IMAGE_MODEL = "gemini-nano-banana-2.1"
        private const val FALLBACK_IMAGE_MODEL = "gemini-3.1-flash-lite-image"
        private const val TIMEOUT_MS = 60_000L
        private const val MAX_REF_DIMENSION = 768
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedReferenceBitmap: Bitmap? = null

    private fun loadCanonicalReferenceBitmap(): Bitmap {
        cachedReferenceBitmap?.let { if (!it.isRecycled) return it }
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.arushi_normal, opts)
            ?: throw IllegalStateException("Canonical reference portrait resource missing.")
        val largest = max(raw.width, raw.height)
        val scaled = if (largest > MAX_REF_DIMENSION) {
            val ratio = MAX_REF_DIMENSION.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).roundToInt().coerceAtLeast(1),
                (raw.height * ratio).roundToInt().coerceAtLeast(1),
                true
            ).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }
        cachedReferenceBitmap = scaled
        return scaled
    }

    private fun buildIdentityPreservingPrompt(stylePrompt: String, mood: String): String {
        val moodDesc = when (mood.trim().lowercase()) {
            "happy", "playful" -> "warm cheerful playful smile"
            "shy", "blushing" -> "soft shy expression with subtle rosy cheeks"
            "angry", "feisty" -> "cute playful pouty expression"
            "teasing" -> "cheeky amused slight smirk"
            else -> "natural warm friendly expression"
        }
        return "Edit this portrait of the exact same young Indian woman (Arushi) to change her outfit, styling, and background vibe to: \"$stylePrompt\". " +
            "CRITICAL IDENTITY CONSISTENCY: Keep her EXACT same face, eyes, eyebrows, nose, lips, skin tone, facial structure, and hair identity from the reference portrait. " +
            "Give her a $moodDesc. Keep the framing as a flattering upper-body studio portrait matching the composition of the reference image, with rich lighting, clean dark/obsidian-friendly aesthetics, high photographic detail, and zero text or watermarks. " +
            "Safe, tasteful, fully clothed PG portrait only."
    }

    suspend fun generateAvatarLook(
        apiKey: String,
        stylePrompt: String,
        mood: String
    ): AvatarGenerationResult = withContext(Dispatchers.IO) {
        val cleanedStyle = stylePrompt.trim()
        if (cleanedStyle.isEmpty()) {
            return@withContext AvatarGenerationResult.Failure("Style description was empty.")
        }

        val referenceBitmap = try {
            loadCanonicalReferenceBitmap()
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading reference portrait", e)
            return@withContext AvatarGenerationResult.Failure("Could not load base reference portrait.")
        }

        val editInstruction = buildIdentityPreservingPrompt(cleanedStyle, mood)
        val trimmedKey = apiKey.trim()
        val hasFirebase = FirebaseApp.getApps(context).isNotEmpty()

        return@withContext try {
            withTimeout(TIMEOUT_MS) {
                if (trimmedKey.isNotEmpty()) {
                    generateViaRestApi(trimmedKey, referenceBitmap, editInstruction)
                } else if (hasFirebase) {
                    generateViaFirebaseAi(referenceBitmap, editInstruction)
                } else {
                    AvatarGenerationResult.Failure("Gemini API key required to generate new looks.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            logger.log("AVATAR_AI", "Avatar generation timed out after 60s", isError = true)
            AvatarGenerationResult.Failure("Generating that look took too long. Let's try again in a moment.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            logger.log("AVATAR_AI", "Avatar generation failed: $msg", isError = true, throwable = e)
            if (isSafetyMessage(msg)) {
                AvatarGenerationResult.SafetyBlocked(msg)
            } else {
                AvatarGenerationResult.Failure(msg.ifBlank { "Image generation failed." })
            }
        }
    }

    private suspend fun generateViaFirebaseAi(
        referenceBitmap: Bitmap,
        editInstruction: String
    ): AvatarGenerationResult {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_IMAGE_MODEL,
            generationConfig = config
        )
        val response = model.generateContent(
            content {
                image(referenceBitmap)
                text(editInstruction)
            }
        )
        val candidate = response.candidates.firstOrNull()
        val finishReason = candidate?.finishReason?.name.orEmpty()
        if (isSafetyMessage(finishReason)) {
            return AvatarGenerationResult.SafetyBlocked("Blocked by safety filter ($finishReason)")
        }
        val imagePart = candidate?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()
        val bitmap = imagePart?.image
        return if (bitmap != null) {
            logger.log("AVATAR_AI", "Generated look via Firebase AI Logic ($PRIMARY_IMAGE_MODEL)")
            AvatarGenerationResult.Success(bitmap)
        } else {
            AvatarGenerationResult.Failure("Model did not return an image.")
        }
    }

    private fun generateViaRestApi(
        apiKey: String,
        referenceBitmap: Bitmap,
        editInstruction: String
    ): AvatarGenerationResult {
        val refBytes = ByteArrayOutputStream().use { out ->
            referenceBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
        val refBase64 = Base64.encodeToString(refBytes, Base64.NO_WRAP)
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val modelsToTry = listOf(PRIMARY_IMAGE_MODEL, FALLBACK_IMAGE_MODEL)
        var lastError = "Image generation failed."

        for ((index, modelName) in modelsToTry.withIndex()) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$encodedKey"
            val bodyJson = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject {
                                put("inline_data", buildJsonObject {
                                    put("mime_type", JsonPrimitive("image/jpeg"))
                                    put("data", JsonPrimitive(refBase64))
                                })
                            })
                            add(buildJsonObject {
                                put("text", JsonPrimitive(editInstruction))
                            })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("responseModalities", buildJsonArray {
                        add(JsonPrimitive("IMAGE"))
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()

            val (code, rawBody) = okHttpClient.newCall(request).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }

            if (code !in 200..299) {
                val errMsg = runCatching {
                    json.parseToJsonElement(rawBody).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull() ?: "HTTP $code"
                lastError = errMsg
                logger.log("AVATAR_AI", "REST image model $modelName returned HTTP $code: $errMsg", isError = true)
                if (isSafetyMessage(errMsg)) {
                    return AvatarGenerationResult.SafetyBlocked(errMsg)
                }
                val isAuth = code == 401 || code == 403
                val canTryFallback = !isAuth && index < modelsToTry.lastIndex &&
                    (code == 404 || code == 429 || code >= 500 || errMsg.contains("not found", ignoreCase = true))
                if (canTryFallback) continue
                return AvatarGenerationResult.Failure(errMsg)
            }

            val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
                ?: return AvatarGenerationResult.Failure("Invalid response from image generator.")

            val promptBlock = root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (isSafetyMessage(promptBlock)) {
                return AvatarGenerationResult.SafetyBlocked("Safety block: $promptBlock")
            }

            val candidate = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            val finishReason = candidate?.get("finishReason")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (isSafetyMessage(finishReason)) {
                return AvatarGenerationResult.SafetyBlocked("Safety block: $finishReason")
            }

            val parts = candidate?.get("content")?.jsonObject?.get("parts")?.jsonArray.orEmpty()
            val inlineObj = parts.firstNotNullOfOrNull { el ->
                val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
                (obj["inlineData"] as? JsonObject) ?: (obj["inline_data"] as? JsonObject)
            }
            val b64 = inlineObj?.get("data")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (b64.isEmpty()) {
                lastError = "No image data returned by $modelName."
                if (index < modelsToTry.lastIndex) continue
                return AvatarGenerationResult.Failure(lastError)
            }

            val decodedBytes = Base64.decode(b64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            if (bitmap != null) {
                logger.log("AVATAR_AI", "Generated look via REST ($modelName, ${bitmap.width}x${bitmap.height})")
                return AvatarGenerationResult.Success(bitmap)
            }
        }

        return AvatarGenerationResult.Failure(lastError)
    }

    private fun isSafetyMessage(text: String): Boolean {
        val lower = text.lowercase()
        return "safety" in lower || "blocked" in lower || "prohibited" in lower || "recitation" in lower
    }
}
