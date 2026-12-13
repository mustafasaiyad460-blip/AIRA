package com.example.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ElevenLabsTtsClient(
    private val logger: PipelineLogger
) {
    companion object {
        private const val BASE_URL = "https://api.elevenlabs.io/v1/text-to-speech"
        private const val MODEL_ID = "eleven_flash_v2_5"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val activeCall = AtomicReference<Call?>(null)

    fun cancelActive() {
        activeCall.getAndSet(null)?.cancel()
    }

    suspend fun streamSpeechPcm24k(
        text: String,
        apiKey: String,
        voiceId: String,
        onPcmChunk: (ByteArray) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        val cleanKey = apiKey.trim()
        val cleanVoice = voiceId.trim()
        if (cleanText.isEmpty() || cleanKey.isEmpty() || cleanVoice.isEmpty()) {
            return@withContext false
        }

        val url = "$BASE_URL/$cleanVoice/stream?output_format=pcm_24000&optimize_streaming_latency=3"
        val bodyJson = buildJsonObject {
            put("text", JsonPrimitive(cleanText))
            put("model_id", JsonPrimitive(MODEL_ID))
            put("voice_settings", buildJsonObject {
                put("stability", JsonPrimitive(0.55))
                put("similarity_boost", JsonPrimitive(0.82))
                put("style", JsonPrimitive(0.25))
                put("use_speaker_boost", JsonPrimitive(true))
            })
        }.toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("xi-api-key", cleanKey)
            .addHeader("Accept", "audio/pcm")
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .build()

        val call = client.newCall(request)
        activeCall.set(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errText = response.body?.string()?.take(200).orEmpty()
                    logger.log(
                        "ELEVENLABS",
                        "TTS failed (HTTP ${response.code}): $errText",
                        isError = true
                    )
                    return@withContext false
                }

                val stream = response.body?.byteStream() ?: return@withContext false
                val buffer = ByteArray(4096)
                var hasCarry = false
                var carryByte: Byte = 0
                var totalBytes = 0

                while (true) {
                    coroutineContext.ensureActive()
                    val read = stream.read(buffer)
                    if (read <= 0) break

                    val merged = if (hasCarry) {
                        ByteArray(read + 1).also {
                            it[0] = carryByte
                            System.arraycopy(buffer, 0, it, 1, read)
                        }
                    } else {
                        buffer.copyOf(read)
                    }

                    if (merged.size % 2 != 0) {
                        carryByte = merged[merged.lastIndex]
                        hasCarry = true
                        if (merged.size > 1) {
                            val evenSlice = merged.copyOf(merged.size - 1)
                            totalBytes += evenSlice.size
                            onPcmChunk(evenSlice)
                        }
                    } else {
                        hasCarry = false
                        totalBytes += merged.size
                        onPcmChunk(merged)
                    }
                }
                logger.log("ELEVENLABS", "Streamed $totalBytes PCM bytes (voice=$cleanVoice)")
                totalBytes > 0
            }
        } catch (e: Exception) {
            if (!call.isCanceled()) {
                logger.log("ELEVENLABS", "TTS streaming error", isError = true, throwable = e)
            }
            false
        } finally {
            activeCall.compareAndSet(call, null)
        }
    }
}
