package com.example.assistant

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.voice.VoiceInteractionService

/**
 * Registers Arushi as an Android Default Digital Assistant option in system settings.
 * Long-pressing Power or swiping from the corner opens ArushiVoiceInteractionSession
 * directly over the current screen without launching MainActivity.
 */
class ArushiVoiceInteractionService : VoiceInteractionService() {

    companion object {
        fun isDefaultAssistant(context: Context): Boolean {
            val expectedPkg = context.packageName
            val assistantComponent = runCatching {
                Settings.Secure.getString(context.contentResolver, "assistant")
            }.getOrNull().orEmpty()
            val voiceServiceComponent = runCatching {
                Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
            }.getOrNull().orEmpty()

            val parsedAssistant = ComponentName.unflattenFromString(assistantComponent)
            val parsedVoiceService = ComponentName.unflattenFromString(voiceServiceComponent)

            return parsedAssistant?.packageName == expectedPkg ||
                parsedVoiceService?.packageName == expectedPkg
        }

        fun openAssistantSettings(context: Context) {
            val candidates = listOf(
                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            for (intent in candidates) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val started = runCatching {
                    context.startActivity(intent)
                }.isSuccess
                if (started) return
            }
        }
    }
}
