package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.VoiceLockStrictness
import com.example.audio.VoiceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.voiceProfileDataStore by preferencesDataStore(name = "arushi_voice_profile")

class VoiceProfileRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val profileJsonKey = stringPreferencesKey("owner_voice_profile_json")

    val voiceProfileFlow: Flow<VoiceProfile?> = context.voiceProfileDataStore.data.map { prefs ->
        val raw = prefs[profileJsonKey] ?: return@map null
        runCatching { json.decodeFromString<VoiceProfile>(raw) }.getOrNull()
    }

    suspend fun getVoiceProfile(): VoiceProfile? = voiceProfileFlow.first()

    suspend fun saveVoiceProfile(profile: VoiceProfile) {
        val encoded = json.encodeToString(profile)
        context.voiceProfileDataStore.edit { prefs ->
            prefs[profileJsonKey] = encoded
        }
    }

    suspend fun updateSettings(
        enabled: Boolean? = null,
        strictness: VoiceLockStrictness? = null,
        requireStartConfirmation: Boolean? = null
    ) {
        context.voiceProfileDataStore.edit { prefs ->
            val current = prefs[profileJsonKey]?.let {
                runCatching { json.decodeFromString<VoiceProfile>(it) }.getOrNull()
            } ?: return@edit

            val updated = current.copy(
                enabled = enabled ?: current.enabled,
                strictness = strictness ?: current.strictness,
                requireStartConfirmation = requireStartConfirmation ?: current.requireStartConfirmation
            )
            prefs[profileJsonKey] = json.encodeToString(updated)
        }
    }

    suspend fun clearVoiceProfile() {
        context.voiceProfileDataStore.edit { prefs ->
            prefs.remove(profileJsonKey)
        }
    }
}
