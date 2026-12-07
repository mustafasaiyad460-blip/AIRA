package com.example.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.audio.PipelineLogger
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject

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

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openWhatsApp(): DeviceActionResult {
        logger.log("TOOL_EXEC", "Executing openWhatsApp()")
        val packages = allowedApps["whatsapp"].orEmpty()
        for (pkg in packages) {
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
                    break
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
            onRequestContactsPermission()
            val msg = "Contacts permission is not granted yet. Tell the user you asked for Contacts access on screen so you can look up $queryName."
            logger.log("TOOL_EXEC", "Contacts permission missing for callContact($queryName)", isError = true)
            return DeviceActionResult(
                success = false,
                toolName = "callContact",
                summary = "Contacts permission needed",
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

    private fun searchContactsByName(query: String): List<ContactMatch> {
        val results = linkedMapOf<String, ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?"
        val selectionArgs = arrayOf("%${query.lowercase()}%")

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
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
                        val key = "${name.lowercase()}|$normalizedNum"
                        if (!results.containsKey(key)) {
                            results[key] = ContactMatch(name = name, number = normalizedNum)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            logger.log("TOOL_EXEC", "Contacts query failed", isError = true, throwable = e)
        }
        return results.values.toList()
    }
}
