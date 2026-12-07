package com.example.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.audio.PipelineLogger
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.util.Locale

data class DeviceActionResult(
    val success: Boolean,
    val toolName: String,
    val summary: String,
    val payload: JsonObject,
    val needsContactsPermission: Boolean = false
)

data class ContactMatch(
    val name: String,
    val number: String
)

private sealed interface PendingContactAction {
    data class CallContact(val contactName: String) : PendingContactAction
    data class WhatsAppMessage(val recipient: String, val message: String) : PendingContactAction
    data class SmsMessage(val recipient: String, val message: String) : PendingContactAction
}

class AndroidDeviceActions(
    private val context: Context,
    private val logger: PipelineLogger,
    private val onRequestContactsPermission: () -> Unit
) {
    private val allowedApps: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube"),
        "instagram" to listOf("com.instagram.android"),
        "spotify" to listOf("com.spotify.music"),
        "maps" to listOf("com.google.android.apps.maps"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "chrome" to listOf("com.android.chrome"),
        "browser" to listOf("com.android.chrome"),
        "gmail" to listOf("com.google.android.gm"),
        "phone" to listOf("com.google.android.dialer"),
        "dialer" to listOf("com.google.android.dialer")
    )

    private val appWebFallbacks: Map<String, String> = mapOf(
        "whatsapp" to "https://wa.me/",
        "youtube" to "https://www.youtube.com/",
        "instagram" to "https://www.instagram.com/",
        "maps" to "https://maps.google.com/",
        "google maps" to "https://maps.google.com/"
    )

    private val isoCountryCallingCodes: Map<String, String> = mapOf(
        "IN" to "91",
        "PK" to "92",
        "BD" to "880",
        "NP" to "977",
        "LK" to "94",
        "AE" to "971",
        "SA" to "966",
        "QA" to "974",
        "KW" to "965",
        "OM" to "968",
        "BH" to "973",
        "US" to "1",
        "CA" to "1",
        "GB" to "44",
        "AU" to "61",
        "NZ" to "64",
        "DE" to "49",
        "FR" to "33",
        "ES" to "34",
        "IT" to "39",
        "SG" to "65",
        "MY" to "60",
        "ID" to "62",
        "PH" to "63",
        "TR" to "90",
        "ZA" to "27",
        "NG" to "234",
        "KE" to "254",
        "EG" to "20"
    )

    @Volatile
    private var pendingContactAction: PendingContactAction? = null

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun resumePendingContactAction(): DeviceActionResult? {
        val pending = pendingContactAction ?: return null
        if (!hasContactsPermission()) return null
        pendingContactAction = null
        return when (pending) {
            is PendingContactAction.CallContact -> callContact(pending.contactName)
            is PendingContactAction.WhatsAppMessage ->
                sendWhatsAppMessage(pending.recipient, pending.message)
            is PendingContactAction.SmsMessage ->
                sendSmsMessage(pending.recipient, pending.message)
        }
    }

    fun openWhatsApp(): DeviceActionResult {
        logger.log("TOOL_EXEC", "Executing openWhatsApp()")
        val pkg = findInstalledWhatsAppPackage()
        if (pkg != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                return try {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    val msg = "Opened WhatsApp ($pkg)."
                    logger.log("TOOL_EXEC", msg)
                    DeviceActionResult(
                        success = true,
                        toolName = "openWhatsApp",
                        summary = "Opened WhatsApp",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(true))
                            put("package", JsonPrimitive(pkg))
                            put("message", JsonPrimitive(msg))
                        }
                    )
                } catch (e: Exception) {
                    logger.log("TOOL_EXEC", "Failed launching $pkg", isError = true, throwable = e)
                    DeviceActionResult(
                        success = false,
                        toolName = "openWhatsApp",
                        summary = "Failed opening WhatsApp",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(false))
                            put("message", JsonPrimitive("Could not launch WhatsApp: ${e.localizedMessage ?: "unknown"}"))
                        }
                    )
                }
            }
        }

        val msg = "WhatsApp is not installed on this device or cannot be opened."
        logger.log("TOOL_EXEC", msg, isError = true)
        return DeviceActionResult(
            success = false,
            toolName = "openWhatsApp",
            summary = "WhatsApp not installed",
            payload = buildJsonObject {
                put("success", JsonPrimitive(false))
                put("message", JsonPrimitive(msg))
            }
        )
    }

    fun sendWhatsAppMessage(recipientRaw: String, messageRaw: String): DeviceActionResult {
        val recipient = recipientRaw.trim()
        val messageText = messageRaw.trim()
        logger.log("TOOL_EXEC", "Executing sendWhatsAppMessage(recipient='$recipient', length=${messageText.length})")

        if (messageText.isEmpty()) {
            val msg = "Message text is empty. Ask the user what text they want to send to ${recipient.ifBlank { "the contact" }} before opening WhatsApp."
            return DeviceActionResult(
                success = false,
                toolName = "sendWhatsAppMessage",
                summary = "Need message text",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("missingMessageText", JsonPrimitive(true))
                    put("recipient", JsonPrimitive(recipient))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        if (recipient.isEmpty()) {
            return launchWhatsAppWithTextOnly(
                messageText = messageText,
                reason = "No specific recipient name or number was provided, so WhatsApp contact picker was opened with the message text written."
            )
        }

        if (isPhoneNumberInput(recipient)) {
            val waDigits = formatNumberForWhatsApp(recipient)
            return launchWhatsAppChatWithText(
                waDigits = waDigits,
                messageText = messageText,
                displayRecipient = recipient
            )
        }

        if (!hasContactsPermission()) {
            pendingContactAction = PendingContactAction.WhatsAppMessage(recipient, messageText)
            onRequestContactsPermission()
            val msg = "Contacts permission is needed to find $recipient's number. Tell the user you put a Contacts permission prompt on the screen—once they tap Allow Contacts, you will automatically open $recipient's WhatsApp chat with the message written."
            logger.log("TOOL_EXEC", "Contacts permission requested for sendWhatsAppMessage($recipient)")
            return DeviceActionResult(
                success = false,
                toolName = "sendWhatsAppMessage",
                summary = "Allow Contacts to message $recipient",
                needsContactsPermission = true,
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("permissionRequired", JsonPrimitive("READ_CONTACTS"))
                    put("recipient", JsonPrimitive(recipient))
                    put("messageText", JsonPrimitive(messageText))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        val matches = searchContactsByName(recipient)
        logger.log("TOOL_EXEC", "WhatsApp contact search for '$recipient' found ${matches.size} match(es)")

        return when {
            matches.isEmpty() -> {
                launchWhatsAppWithTextOnly(
                    messageText = messageText,
                    reason = "No contact matching '$recipient' was found in phone contacts, so I opened WhatsApp's contact picker with the full message already written. Tell the user to tap '$recipient' in WhatsApp and press Send."
                )
            }
            matches.size == 1 -> {
                val match = matches.first()
                val waDigits = formatNumberForWhatsApp(match.number)
                launchWhatsAppChatWithText(
                    waDigits = waDigits,
                    messageText = messageText,
                    displayRecipient = match.name
                )
            }
            else -> {
                val namesText = matches.take(5).joinToString("; ") { "${it.name} (${it.number})" }
                val msg = "Found ${matches.size} contacts matching '$recipient': $namesText. Do NOT guess. Ask the user which one they want to message on WhatsApp, then call sendWhatsAppMessage with that exact contact name or phone number."
                DeviceActionResult(
                    success = false,
                    toolName = "sendWhatsAppMessage",
                    summary = "Multiple contacts match $recipient",
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(false))
                        put("ambiguous", JsonPrimitive(true))
                        put("matchCount", JsonPrimitive(matches.size))
                        put("matches", JsonPrimitive(namesText))
                        put("messageText", JsonPrimitive(messageText))
                        put("message", JsonPrimitive(msg))
                    }
                )
            }
        }
    }

    fun sendSmsMessage(recipientRaw: String, messageRaw: String): DeviceActionResult {
        val recipient = recipientRaw.trim()
        val messageText = messageRaw.trim()
        logger.log("TOOL_EXEC", "Executing sendSmsMessage(recipient='$recipient', length=${messageText.length})")

        if (messageText.isEmpty()) {
            val msg = "Message text is empty. Ask the user what SMS text they want to send to ${recipient.ifBlank { "the contact" }}."
            return DeviceActionResult(
                success = false,
                toolName = "sendSmsMessage",
                summary = "Need SMS text",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("missingMessageText", JsonPrimitive(true))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        val resolvedNumber: String
        val displayRecipient: String

        if (recipient.isEmpty()) {
            resolvedNumber = ""
            displayRecipient = "Messages"
        } else if (isPhoneNumberInput(recipient)) {
            resolvedNumber = recipient.filter { it.isDigit() || it == '+' }
            displayRecipient = resolvedNumber
        } else {
            if (!hasContactsPermission()) {
                pendingContactAction = PendingContactAction.SmsMessage(recipient, messageText)
                onRequestContactsPermission()
                val msg = "Contacts permission is needed to find $recipient's number. Tell the user you asked for Contacts access on screen so you can compose the SMS right away."
                logger.log("TOOL_EXEC", "Contacts permission requested for sendSmsMessage($recipient)")
                return DeviceActionResult(
                    success = false,
                    toolName = "sendSmsMessage",
                    summary = "Allow Contacts to SMS $recipient",
                    needsContactsPermission = true,
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(false))
                        put("permissionRequired", JsonPrimitive("READ_CONTACTS"))
                        put("message", JsonPrimitive(msg))
                    }
                )
            }

            val matches = searchContactsByName(recipient)
            when {
                matches.isEmpty() -> {
                    val msg = "No contact matching '$recipient' was found in your phone contacts."
                    return DeviceActionResult(
                        success = false,
                        toolName = "sendSmsMessage",
                        summary = "Contact '$recipient' not found",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(false))
                            put("matchCount", JsonPrimitive(0))
                            put("message", JsonPrimitive(msg))
                        }
                    )
                }
                matches.size == 1 -> {
                    resolvedNumber = matches.first().number
                    displayRecipient = matches.first().name
                }
                else -> {
                    val namesText = matches.take(5).joinToString("; ") { "${it.name} (${it.number})" }
                    val msg = "Found ${matches.size} contacts matching '$recipient': $namesText. Ask the user which one they want to text."
                    return DeviceActionResult(
                        success = false,
                        toolName = "sendSmsMessage",
                        summary = "Multiple matches for $recipient",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(false))
                            put("ambiguous", JsonPrimitive(true))
                            put("matches", JsonPrimitive(namesText))
                            put("message", JsonPrimitive(msg))
                        }
                    )
                }
            }
        }

        return try {
            val smsUri = Uri.parse("smsto:${Uri.encode(resolvedNumber)}")
            val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", messageText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
            val msg = "Opened Messages app for $displayRecipient with the text already written: \"$messageText\". Tell the user to review and tap Send."
            logger.log("TOOL_EXEC", msg)
            DeviceActionResult(
                success = true,
                toolName = "sendSmsMessage",
                summary = "$displayRecipient: $messageText",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(true))
                    put("recipient", JsonPrimitive(displayRecipient))
                    put("phoneNumber", JsonPrimitive(resolvedNumber))
                    put("messageText", JsonPrimitive(messageText))
                    put("preFilled", JsonPrimitive(true))
                    put("message", JsonPrimitive(msg))
                }
            )
        } catch (e: Exception) {
            val msg = "Could not open the SMS app on this device: ${e.localizedMessage ?: "unsupported"}"
            logger.log("TOOL_EXEC", msg, isError = true, throwable = e)
            DeviceActionResult(
                success = false,
                toolName = "sendSmsMessage",
                summary = "SMS app unavailable",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }
    }

    private fun launchWhatsAppChatWithText(
        waDigits: String,
        messageText: String,
        displayRecipient: String
    ): DeviceActionResult {
        val pkg = findInstalledWhatsAppPackage()
        val encodedText = Uri.encode(messageText)
        val candidates = buildList {
            if (pkg != null) {
                add(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("whatsapp://send?phone=$waDigits&text=$encodedText")
                    ).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                add(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://api.whatsapp.com/send?phone=$waDigits&text=$encodedText")
                    ).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            add(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/$waDigits?text=$encodedText")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        for (intent in candidates) {
            try {
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    val msg = "Opened $displayRecipient's WhatsApp chat with your message already written: \"$messageText\". Tell the user to tap Send in WhatsApp."
                    logger.log("TOOL_EXEC", "WhatsApp chat opened for $displayRecipient ($waDigits)")
                    return DeviceActionResult(
                        success = true,
                        toolName = "sendWhatsAppMessage",
                        summary = "$displayRecipient: $messageText",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(true))
                            put("recipient", JsonPrimitive(displayRecipient))
                            put("phoneNumber", JsonPrimitive(waDigits))
                            put("messageText", JsonPrimitive(messageText))
                            put("preFilled", JsonPrimitive(true))
                            put("message", JsonPrimitive(msg))
                        }
                    )
                }
            } catch (e: Exception) {
                logger.log("TOOL_EXEC", "WhatsApp intent attempt failed: ${e.message}")
            }
        }

        val msg = "WhatsApp is not installed or could not open the chat with $displayRecipient."
        logger.log("TOOL_EXEC", msg, isError = true)
        return DeviceActionResult(
            success = false,
            toolName = "sendWhatsAppMessage",
            summary = "Could not open WhatsApp chat",
            payload = buildJsonObject {
                put("success", JsonPrimitive(false))
                put("message", JsonPrimitive(msg))
            }
        )
    }

    private fun launchWhatsAppWithTextOnly(
        messageText: String,
        reason: String
    ): DeviceActionResult {
        val pkg = findInstalledWhatsAppPackage()
        val encodedText = Uri.encode(messageText)
        val candidates = buildList {
            if (pkg != null) {
                add(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, messageText)
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                add(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("whatsapp://send?text=$encodedText")
                    ).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            add(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/?text=$encodedText")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        for (intent in candidates) {
            try {
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    logger.log("TOOL_EXEC", "Opened WhatsApp picker with pre-filled text")
                    return DeviceActionResult(
                        success = true,
                        toolName = "sendWhatsAppMessage",
                        summary = "Pick chat: $messageText",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(true))
                            put("pickerOpened", JsonPrimitive(true))
                            put("messageText", JsonPrimitive(messageText))
                            put("preFilled", JsonPrimitive(true))
                            put("message", JsonPrimitive(reason))
                        }
                    )
                }
            } catch (e: Exception) {
                logger.log("TOOL_EXEC", "WhatsApp picker attempt failed: ${e.message}")
            }
        }

        val msg = "WhatsApp is not installed on this device."
        logger.log("TOOL_EXEC", msg, isError = true)
        return DeviceActionResult(
            success = false,
            toolName = "sendWhatsAppMessage",
            summary = "WhatsApp not installed",
            payload = buildJsonObject {
                put("success", JsonPrimitive(false))
                put("message", JsonPrimitive(msg))
            }
        )
    }

    private fun findInstalledWhatsAppPackage(): String? {
        val packages = allowedApps["whatsapp"].orEmpty()
        for (pkg in packages) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) return pkg
            val installed = runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
            }.isSuccess
            if (installed) return pkg
        }
        return null
    }

    fun openApp(appNameRaw: String): DeviceActionResult {
        val normalized = appNameRaw.trim().lowercase()
        logger.log("TOOL_EXEC", "Executing openApp(appName=$appNameRaw)")

        if (normalized == "whatsapp" || normalized == "whats app") {
            return openWhatsApp()
        }

        val candidates = allowedApps[normalized]
        if (candidates == null) {
            val supportedList = allowedApps.keys.distinct().joinToString(", ")
            val msg = "App '$appNameRaw' is not in the safe allowlist. Supported apps: $supportedList."
            logger.log("TOOL_EXEC", msg, isError = true)
            return DeviceActionResult(
                success = false,
                toolName = "openApp",
                summary = "Unsupported app: $appNameRaw",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        for (pkg in candidates) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                try {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    val msg = "Opened $appNameRaw."
                    logger.log("TOOL_EXEC", msg)
                    return DeviceActionResult(
                        success = true,
                        toolName = "openApp",
                        summary = "Opened $appNameRaw",
                        payload = buildJsonObject {
                            put("success", JsonPrimitive(true))
                            put("appName", JsonPrimitive(appNameRaw))
                            put("package", JsonPrimitive(pkg))
                            put("message", JsonPrimitive(msg))
                        }
                    )
                } catch (e: Exception) {
                    logger.log("TOOL_EXEC", "Failed launching $pkg", isError = true, throwable = e)
                }
            }
        }

        val fallbackUrl = appWebFallbacks[normalized]
        if (fallbackUrl != null) {
            val webResult = openUrl(fallbackUrl)
            if (webResult.success) {
                return DeviceActionResult(
                    success = true,
                    toolName = "openApp",
                    summary = "Opened $appNameRaw in browser",
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(true))
                        put("openedInBrowser", JsonPrimitive(true))
                        put("message", JsonPrimitive("$appNameRaw app wasn't installed, so I opened it in the browser ($fallbackUrl)."))
                    }
                )
            }
        }

        val msg = "$appNameRaw is not installed on this device."
        logger.log("TOOL_EXEC", msg, isError = true)
        return DeviceActionResult(
            success = false,
            toolName = "openApp",
            summary = "$appNameRaw not installed",
            payload = buildJsonObject {
                put("success", JsonPrimitive(false))
                put("message", JsonPrimitive(msg))
            }
        )
    }

    fun openUrl(urlRaw: String): DeviceActionResult {
        val trimmed = urlRaw.trim()
        logger.log("TOOL_EXEC", "Executing openUrl(url=$trimmed)")

        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("data:")) {
            val msg = "Blocked unsafe URL scheme."
            logger.log("TOOL_EXEC", msg, isError = true)
            return DeviceActionResult(
                success = false,
                toolName = "openUrl",
                summary = "Blocked unsafe URL",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        val normalizedUrl = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> ""
        }

        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull()
        if (normalizedUrl.isEmpty() || uri == null || uri.host.isNullOrBlank()) {
            val msg = "Invalid URL '$urlRaw'. Please provide a valid website address."
            logger.log("TOOL_EXEC", msg, isError = true)
            return DeviceActionResult(
                success = false,
                toolName = "openUrl",
                summary = "Invalid URL",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val msg = "Opened $normalizedUrl in browser."
            logger.log("TOOL_EXEC", msg)
            DeviceActionResult(
                success = true,
                toolName = "openUrl",
                summary = "Opened ${uri.host}",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(true))
                    put("url", JsonPrimitive(normalizedUrl))
                    put("message", JsonPrimitive(msg))
                }
            )
        } catch (e: ActivityNotFoundException) {
            val msg = "No browser app found to open $normalizedUrl."
            logger.log("TOOL_EXEC", msg, isError = true, throwable = e)
            DeviceActionResult(
                success = false,
                toolName = "openUrl",
                summary = "No browser available",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        } catch (e: Exception) {
            val msg = "Could not open URL: ${e.localizedMessage ?: "unknown error"}"
            logger.log("TOOL_EXEC", msg, isError = true, throwable = e)
            DeviceActionResult(
                success = false,
                toolName = "openUrl",
                summary = "Failed to open URL",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }
    }

    fun makeCall(phoneNumberRaw: String): DeviceActionResult {
        val cleaned = phoneNumberRaw.trim().filter { it.isDigit() || it == '+' }
        logger.log("TOOL_EXEC", "Executing makeCall(phoneNumber=$cleaned)")
        if (cleaned.count { it.isDigit() } < 3) {
            val msg = "Invalid phone number '$phoneNumberRaw'."
            logger.log("TOOL_EXEC", msg, isError = true)
            return DeviceActionResult(
                success = false,
                toolName = "makeCall",
                summary = "Invalid phone number",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            val msg = "Opened the phone dialer with number $cleaned ready to call."
            logger.log("TOOL_EXEC", msg)
            DeviceActionResult(
                success = true,
                toolName = "makeCall",
                summary = "Dialer opened: $cleaned",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(true))
                    put("phoneNumber", JsonPrimitive(cleaned))
                    put("dialerOpened", JsonPrimitive(true))
                    put("message", JsonPrimitive(msg))
                }
            )
        } catch (e: Exception) {
            val msg = "Could not open phone dialer on this device: ${e.localizedMessage ?: "unsupported"}"
            logger.log("TOOL_EXEC", msg, isError = true, throwable = e)
            DeviceActionResult(
                success = false,
                toolName = "makeCall",
                summary = "Dialer unavailable",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive(msg))
                }
            )
        }
    }

    fun callContact(contactNameRaw: String): DeviceActionResult {
        val queryName = contactNameRaw.trim()
        logger.log("TOOL_EXEC", "Executing callContact(contactName=$queryName)")

        if (queryName.isEmpty()) {
            return DeviceActionResult(
                success = false,
                toolName = "callContact",
                summary = "No contact name given",
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("message", JsonPrimitive("No contact name was provided."))
                }
            )
        }

        if (!hasContactsPermission()) {
            pendingContactAction = PendingContactAction.CallContact(queryName)
            onRequestContactsPermission()
            val msg = "Contacts permission is not granted yet. Tell the user you asked for Contacts access on screen so you can look up $queryName."
            logger.log("TOOL_EXEC", "Contacts permission requested for callContact($queryName)")
            return DeviceActionResult(
                success = false,
                toolName = "callContact",
                summary = "Allow Contacts to call $queryName",
                needsContactsPermission = true,
                payload = buildJsonObject {
                    put("success", JsonPrimitive(false))
                    put("permissionRequired", JsonPrimitive("READ_CONTACTS"))
                    put("message", JsonPrimitive(msg))
                }
            )
        }

        val matches = searchContactsByName(queryName)
        logger.log("TOOL_EXEC", "Contacts search for '$queryName' found ${matches.size} distinct match(es)")

        return when {
            matches.isEmpty() -> {
                val msg = "No contact matching '$queryName' was found in the device contacts."
                DeviceActionResult(
                    success = false,
                    toolName = "callContact",
                    summary = "Contact '$queryName' not found",
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(false))
                        put("matchCount", JsonPrimitive(0))
                        put("message", JsonPrimitive(msg))
                    }
                )
            }
            matches.size == 1 -> {
                val match = matches.first()
                val dialResult = makeCall(match.number)
                DeviceActionResult(
                    success = dialResult.success,
                    toolName = "callContact",
                    summary = if (dialResult.success) "Dialing ${match.name}" else dialResult.summary,
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(dialResult.success))
                        put("matchCount", JsonPrimitive(1))
                        put("contactName", JsonPrimitive(match.name))
                        put("phoneNumber", JsonPrimitive(match.number))
                        put("message", JsonPrimitive("Found ${match.name} (${match.number}) and opened the dialer."))
                    }
                )
            }
            else -> {
                val namesText = matches.take(5).joinToString("; ") { "${it.name} (${it.number})" }
                val msg = "Found ${matches.size} contacts matching '$queryName': $namesText. Do NOT guess. Ask the user which one they want to call."
                DeviceActionResult(
                    success = false,
                    toolName = "callContact",
                    summary = "Multiple matches for $queryName",
                    payload = buildJsonObject {
                        put("success", JsonPrimitive(false))
                        put("ambiguous", JsonPrimitive(true))
                        put("matchCount", JsonPrimitive(matches.size))
                        put("matches", JsonPrimitive(namesText))
                        put("message", JsonPrimitive(msg))
                    }
                )
            }
        }
    }

    private fun isPhoneNumberInput(raw: String): Boolean {
        val trimmed = raw.trim()
        val digitCount = trimmed.count { it.isDigit() }
        val hasLetters = trimmed.any { it.isLetter() }
        return digitCount >= 5 && !hasLetters
    }

    private fun formatNumberForWhatsApp(rawNumber: String): String {
        val compact = rawNumber.trim().filter { it.isDigit() || it == '+' }
        if (compact.startsWith("+")) {
            return compact.drop(1).filter { it.isDigit() }
        }
        val digitsOnly = compact.filter { it.isDigit() }
        if (digitsOnly.startsWith("00") && digitsOnly.length > 8) {
            return digitsOnly.drop(2)
        }
        val countryCode = detectDefaultCountryCallingCode()
        if (digitsOnly.startsWith("0") && digitsOnly.length >= 10 && countryCode.isNotEmpty()) {
            return countryCode + digitsOnly.drop(1)
        }
        if (digitsOnly.length == 10 && countryCode.isNotEmpty()) {
            return countryCode + digitsOnly
        }
        return digitsOnly
    }

    private fun detectDefaultCountryCallingCode(): String {
        val telephony = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        val isoCandidates = listOfNotNull(
            telephony?.networkCountryIso?.uppercase(Locale.US)?.takeIf { it.length == 2 },
            telephony?.simCountryIso?.uppercase(Locale.US)?.takeIf { it.length == 2 },
            Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 }
        )
        for (iso in isoCandidates) {
            val code = isoCountryCallingCodes[iso]
            if (code != null) return code
        }
        return inferCallingCodeFromSavedContacts() ?: "91"
    }

    private fun inferCallingCodeFromSavedContacts(): String? {
        if (!hasContactsPermission()) return null
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val counts = mutableMapOf<String, Int>()
        val knownCodes = isoCountryCallingCodes.values.distinct().sortedByDescending { it.length }
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (numIdx < 0) return@use
                var scanned = 0
                while (cursor.moveToNext() && scanned < 40) {
                    val raw = cursor.getString(numIdx)?.trim().orEmpty()
                    if (raw.startsWith("+")) {
                        val digits = raw.drop(1).filter { it.isDigit() }
                        val matched = knownCodes.firstOrNull { digits.startsWith(it) }
                        if (matched != null) {
                            counts[matched] = (counts[matched] ?: 0) + 1
                        }
                    }
                    scanned++
                }
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    private fun searchContactsByName(query: String): List<ContactMatch> {
        val direct = queryContactsWithLike(listOf(query.trim().lowercase()))
        if (direct.isNotEmpty()) return deduplicateMatches(direct)

        val stopWords = setOf("ko", "pe", "par", "se", "bhai", "ji", "sahab", "sir", "maam", "the", "to")
        val tokens = query.trim().lowercase()
            .split(Regex("[\\s,._-]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stopWords }

        if (tokens.isEmpty()) return emptyList()
        val tokenMatches = queryContactsWithLike(tokens)
        return deduplicateMatches(tokenMatches)
    }

    private fun queryContactsWithLike(terms: List<String>): List<ContactMatch> {
        val results = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val clauses = terms.joinToString(" OR ") {
            "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?"
        }
        val selectionArgs = terms.map { "%$it%" }.toTypedArray()

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                clauses,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    val normalizedNum = rawNumber.filter { it.isDigit() || it == '+' }
                    if (name.isNotEmpty() && normalizedNum.isNotEmpty()) {
                        results.add(ContactMatch(name = name, number = normalizedNum))
                    }
                }
            }
        } catch (e: Exception) {
            logger.log("TOOL_EXEC", "Contacts query failed", isError = true, throwable = e)
        }
        return results
    }

    private fun deduplicateMatches(raw: List<ContactMatch>): List<ContactMatch> {
        val byNormalizedDigits = linkedMapOf<String, ContactMatch>()
        for (match in raw) {
            val digits = match.number.filter { it.isDigit() }
            val tailKey = if (digits.length >= 10) digits.takeLast(10) else digits
            val existing = byNormalizedDigits[tailKey]
            if (existing == null || (!existing.number.startsWith("+") && match.number.startsWith("+"))) {
                byNormalizedDigits[tailKey] = match
            }
        }
        return byNormalizedDigits.values.toList()
    }
}

