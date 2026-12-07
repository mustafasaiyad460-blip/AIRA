package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.arushiDataStore by preferencesDataStore(name = "arushi_settings")

class ApiKeyRepository(private val context: Context) {
    private val geminiApiKeyPref = stringPreferencesKey("gemini_api_key")

    val apiKeyFlow: Flow<String> = context.arushiDataStore.data.map { prefs ->
        prefs[geminiApiKeyPref].orEmpty().trim()
    }

    suspend fun getApiKey(): String {
        return apiKeyFlow.first()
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

    suspend fun clearApiKey() {
        context.arushiDataStore.edit { prefs ->
            prefs.remove(geminiApiKeyPref)
        }
    }

    companion object {
        fun maskKey(key: String): String {
            val trimmed = key.trim()
            if (trimmed.length <= 8) return if (trimmed.isEmpty()) "" else "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}
