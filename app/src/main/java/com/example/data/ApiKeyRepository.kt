package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.arushiDataStore by preferencesDataStore(name = "arushi_settings")

class ApiKeyRepository(private val context: Context) {
    companion object {
        const val DEFAULT_ELEVENLABS_VOICE_ID = "0hh7H4ZVAtaGpm1VZyEN"
        const val DEFAULT_ELEVENLABS_VOICE_LINK = "https://elevenlabs.io/voices/0hh7H4ZVAtaGpm1VZyEN"
        private const val ENV_PLACEHOLDER = "ELEVENLABS_API_KEY_DEFAULT_VALUE"

        fun maskKey(key: String): String {
            val trimmed = key.trim()
            if (trimmed.length <= 8) return if (trimmed.isEmpty()) "" else "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }

    private val geminiApiKeyPref = stringPreferencesKey("gemini_api_key")
    private val elevenLabsApiKeyPref = stringPreferencesKey("elevenlabs_api_key")
    private val elevenLabsVoiceIdPref = stringPreferencesKey("elevenlabs_voice_id")
    private val activePersonaPref = stringPreferencesKey("active_assistant_persona")

    private val buildConfigElevenLabsKey: String
        get() = runCatching { BuildConfig.ELEVENLABS_API_KEY }.getOrDefault("")
            .trim()
            .takeIf { it.isNotEmpty() && it != ENV_PLACEHOLDER }
            .orEmpty()

    val apiKeyFlow: Flow<String> = context.arushiDataStore.data.map { prefs ->
        prefs[geminiApiKeyPref].orEmpty().trim()
    }

    val elevenLabsApiKeyFlow: Flow<String> = context.arushiDataStore.data.map { prefs ->
        val stored = prefs[elevenLabsApiKeyPref].orEmpty().trim()
        stored.ifEmpty { buildConfigElevenLabsKey }
    }

    val elevenLabsVoiceIdFlow: Flow<String> = context.arushiDataStore.data.map { prefs ->
        prefs[elevenLabsVoiceIdPref].orEmpty().trim().ifEmpty { DEFAULT_ELEVENLABS_VOICE_ID }
    }

    val personaFlow: Flow<AssistantPersona> = context.arushiDataStore.data.map { prefs ->
        AssistantPersona.fromId(prefs[activePersonaPref])
    }

    suspend fun getApiKey(): String = apiKeyFlow.first()

    suspend fun getElevenLabsApiKey(): String = elevenLabsApiKeyFlow.first()

    suspend fun getElevenLabsVoiceId(): String = elevenLabsVoiceIdFlow.first()

    suspend fun getPersona(): AssistantPersona = personaFlow.first()

    suspend fun savePersona(persona: AssistantPersona) {
        context.arushiDataStore.edit { prefs ->
            prefs[activePersonaPref] = persona.id
        }
    }

    suspend fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        context.arushiDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(geminiApiKeyPref)
            } else {
                prefs[geminiApiKeyPref] = cleaned
            }
        }
    }

    suspend fun saveElevenLabsConfig(rawKey: String, rawVoiceId: String = DEFAULT_ELEVENLABS_VOICE_ID) {
        val cleanedKey = rawKey.trim()
        val cleanedVoiceId = rawVoiceId.trim().ifEmpty { DEFAULT_ELEVENLABS_VOICE_ID }
        context.arushiDataStore.edit { prefs ->
            if (cleanedKey.isEmpty()) {
                prefs.remove(elevenLabsApiKeyPref)
            } else {
                prefs[elevenLabsApiKeyPref] = cleanedKey
            }
            prefs[elevenLabsVoiceIdPref] = cleanedVoiceId
        }
    }

    suspend fun clearApiKey() {
        context.arushiDataStore.edit { prefs ->
            prefs.remove(geminiApiKeyPref)
        }
    }

    suspend fun clearElevenLabsApiKey() {
        context.arushiDataStore.edit { prefs ->
            prefs.remove(elevenLabsApiKeyPref)
        }
    }
}
