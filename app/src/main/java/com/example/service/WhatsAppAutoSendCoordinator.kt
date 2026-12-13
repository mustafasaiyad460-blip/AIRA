package com.example.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils

data class PendingWhatsAppAutoSend(
    val recipient: String,
    val expectedMessage: String,
    val expiresAtMs: Long
)

object WhatsAppAutoSendCoordinator {
    @Volatile
    private var pendingSend: PendingWhatsAppAutoSend? = null

    @Volatile
    var onAutoSent: ((recipient: String) -> Unit)? = null

    fun arm(recipient: String, message: String, ttlMs: Long = 18_000L) {
        pendingSend = PendingWhatsAppAutoSend(
            recipient = recipient,
            expectedMessage = message.trim(),
            expiresAtMs = System.currentTimeMillis() + ttlMs
        )
    }

    fun peekArmed(): PendingWhatsAppAutoSend? {
        val current = pendingSend ?: return null
        if (System.currentTimeMillis() > current.expiresAtMs) {
            pendingSend = null
            return null
        }
        return current
    }

    fun disarm() {
        pendingSend = null
    }

    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0
        ) == 1
        if (!enabled) return false

        val expectedComponent = ComponentName(context, ArushiAutoSendService::class.java)
        val flattenedFull = expectedComponent.flattenToString()
        val flattenedShort = expectedComponent.flattenToShortString()
        val settingValue = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(settingValue)
        while (splitter.hasNext()) {
            val service = splitter.next()
            if (service.equals(flattenedFull, ignoreCase = true) ||
                service.equals(flattenedShort, ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }
}
