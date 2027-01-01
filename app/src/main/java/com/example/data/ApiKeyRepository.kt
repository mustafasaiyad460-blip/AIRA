package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.arushiDataStore by preferencesDataStore(name = "arushi_settings")

data class CompanionCustomizationPrefs(
    val selectedAvatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
    val customAvatarPath: String? = null,
    val selectedVoiceName: String = AvatarCatalog.DEFAULT_VOICE_NAME,
    val faceAnimationEnabled: Boolean = true
)

class ApiKeyRepository(private val context: Context) {
    companion object {
        fun maskKey(key: String): String {
            val trimmed = key.trim()
            if (trimmed.length <= 8) return if (trimmed.isEmpty()) "" else "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }

    private val geminiApiKeyPref = stringPreferencesKey("gemini_api_key")
    private val selectedAvatarIdPref = stringPreferencesKey("selected_avatar_id")
    private val customAvatarPathPref = stringPreferencesKey("custom_avatar_path")
    private val selectedVoiceNamePref = stringPreferencesKey("selected_voice_name")
    private val faceAnimationEnabledPref = booleanPreferencesKey("face_animation_enabled")

    val apiKeyFlow: Flow<String> = context.arushiDataStore.data.map { prefs ->
        prefs[geminiApiKeyPref].orEmpty().trim()
    }

    val customizationFlow: Flow<CompanionCustomizationPrefs> = context.arushiDataStore.data.map { prefs ->
        CompanionCustomizationPrefs(
            selectedAvatarId = prefs[selectedAvatarIdPref] ?: AvatarCatalog.DEFAULT_AVATAR_ID,
            customAvatarPath = prefs[customAvatarPathPref]?.takeIf { it.isNotBlank() },
            selectedVoiceName = prefs[selectedVoiceNamePref] ?: AvatarCatalog.DEFAULT_VOICE_NAME,
            faceAnimationEnabled = prefs[faceAnimationEnabledPref] ?: true
        )
    }

    suspend fun getApiKey(): String = apiKeyFlow.first()

    suspend fun getCustomization(): CompanionCustomizationPrefs = customizationFlow.first()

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

    suspend fun clearApiKey() {
        context.arushiDataStore.edit { prefs ->
            prefs.remove(geminiApiKeyPref)
        }
    }

    suspend fun selectBuiltInAvatar(avatarId: String) {
        val valid = AvatarCatalog.builtInAvatars.any { it.id == avatarId }
        val resolved = if (valid) avatarId else AvatarCatalog.DEFAULT_AVATAR_ID
        context.arushiDataStore.edit { prefs ->
            prefs[selectedAvatarIdPref] = resolved
        }
    }

    suspend fun saveCustomAvatarFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val destFile = File(context.filesDir, "custom_companion_avatar.jpg")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            destFile.exists() && destFile.length() > 0L
        }.getOrDefault(false)

        if (!copied) return@withContext null

        val path = destFile.absolutePath
        context.arushiDataStore.edit { prefs ->
            prefs[customAvatarPathPref] = path
            prefs[selectedAvatarIdPref] = AvatarCatalog.CUSTOM_PHOTO_ID
        }
        path
    }

    suspend fun setActiveCustomAvatarPath(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        context.arushiDataStore.edit { prefs ->
            prefs[customAvatarPathPref] = file.absolutePath
            prefs[selectedAvatarIdPref] = AvatarCatalog.CUSTOM_PHOTO_ID
        }
    }

    suspend fun selectVoiceName(voiceName: String) {
        val valid = AvatarCatalog.voiceOptions.any { it.voiceName == voiceName }
        val resolved = if (valid) voiceName else AvatarCatalog.DEFAULT_VOICE_NAME
        context.arushiDataStore.edit { prefs ->
            prefs[selectedVoiceNamePref] = resolved
        }
    }

    suspend fun setFaceAnimationEnabled(enabled: Boolean) {
        context.arushiDataStore.edit { prefs ->
            prefs[faceAnimationEnabledPref] = enabled
        }
    }
}
