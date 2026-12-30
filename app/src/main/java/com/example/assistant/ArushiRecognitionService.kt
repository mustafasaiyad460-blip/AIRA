package com.example.assistant

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Lightweight RecognitionService required by Android's Default Digital Assistant
 * selector (RoleManager / VoiceInputSettings) so Arushi remains validly registered
 * and does not revert to "None" on Android 12+ and OEM skins.
 *
 * Live voice capture runs directly inside ArushiVoiceInteractionSession via
 * ArushiAudioEngine / Gemini Live.
 */
class ArushiRecognitionService : RecognitionService() {

    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        if (listener == null) return
        runCatching {
            listener.readyForSpeech(Bundle())
        }
    }

    override fun onStopListening(listener: Callback?) {
        if (listener == null) return
        runCatching {
            listener.endOfSpeech()
            listener.error(SpeechRecognizer.ERROR_NO_MATCH)
        }
    }

    override fun onCancel(listener: Callback?) {
        // Nothing active to tear down; keep cancellation crash-free.
    }
}
