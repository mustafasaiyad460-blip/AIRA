package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Serializable
data class WardrobeLook(
    val id: String,
    val label: String,
    val stylePrompt: String,
    val mood: String = "normal",
    val filePath: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class WardrobeDailyState(
    val dateKey: String = "",
    val count: Int = 0
)

data class AvatarWardrobeSnapshot(
    val looks: List<WardrobeLook> = emptyList(),
    val generatedToday: Int = 0,
    val dailyLimit: Int = AvatarWardrobeRepository.DAILY_GENERATION_LIMIT,
    val activeWardrobeLookId: String? = null
) {
    val remainingToday: Int
        get() = (dailyLimit - generatedToday).coerceAtLeast(0)

    val canGenerateToday: Boolean
        get() = generatedToday < dailyLimit
}

/**
 * Local file-backed Avatar Wardrobe storing AI-generated portraits and daily generation quota.
 * Lets users switch back to any saved look or the default portrait instantly with zero API cost.
 */
class AvatarWardrobeRepository(private val context: Context) {

    companion object {
        const val DAILY_GENERATION_LIMIT = 5
        private const val WARDROBE_DIR_NAME = "avatar_wardrobe"
        private const val INDEX_FILE_NAME = "wardrobe_index.json"
        private const val QUOTA_FILE_NAME = "wardrobe_quota.json"
        private const val MAX_SAVED_LOOKS = 24
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    private val mutex = Mutex()
    private val wardrobeDir: File
        get() = File(context.filesDir, WARDROBE_DIR_NAME).apply { if (!exists()) mkdirs() }
    private val indexFile: File
        get() = File(wardrobeDir, INDEX_FILE_NAME)
    private val quotaFile: File
        get() = File(wardrobeDir, QUOTA_FILE_NAME)

    private val _snapshot = MutableStateFlow(loadSnapshotSync())
    val snapshot: StateFlow<AvatarWardrobeSnapshot> = _snapshot.asStateFlow()

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun loadSnapshotSync(): AvatarWardrobeSnapshot {
        val looks = runCatching {
            if (!indexFile.exists()) return@runCatching emptyList()
            json.decodeFromString<List<WardrobeLook>>(indexFile.readText())
                .filter { File(it.filePath).exists() }
                .sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())

        val quota = loadQuotaSync()
        return AvatarWardrobeSnapshot(
            looks = looks,
            generatedToday = quota.count,
            dailyLimit = DAILY_GENERATION_LIMIT
        )
    }

    private fun loadQuotaSync(): WardrobeDailyState {
        val today = todayKey()
        return runCatching {
            if (!quotaFile.exists()) return@runCatching WardrobeDailyState(today, 0)
            val stored = json.decodeFromString<WardrobeDailyState>(quotaFile.readText())
            if (stored.dateKey == today) stored else WardrobeDailyState(today, 0)
        }.getOrDefault(WardrobeDailyState(today, 0))
    }

    private fun persistLooksSync(looks: List<WardrobeLook>) {
        runCatching {
            indexFile.writeText(json.encodeToString(looks))
        }
    }

    private fun persistQuotaSync(quota: WardrobeDailyState) {
        runCatching {
            quotaFile.writeText(json.encodeToString(quota))
        }
    }

    suspend fun canGenerateToday(): Boolean = mutex.withLock {
        val quota = loadQuotaSync()
        _snapshot.value = _snapshot.value.copy(generatedToday = quota.count)
        quota.count < DAILY_GENERATION_LIMIT
    }

    suspend fun getRemainingToday(): Int = mutex.withLock {
        val quota = loadQuotaSync()
        _snapshot.value = _snapshot.value.copy(generatedToday = quota.count)
        (DAILY_GENERATION_LIMIT - quota.count).coerceAtLeast(0)
    }

    suspend fun saveGeneratedLook(
        bitmap: Bitmap,
        stylePrompt: String,
        mood: String
    ): WardrobeLook? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val id = "look_${UUID.randomUUID().toString().take(8)}"
            val outFile = File(wardrobeDir, "$id.jpg")
            val saved = runCatching {
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                }
                outFile.exists() && outFile.length() > 0L
            }.getOrDefault(false)

            if (!saved) return@withContext null

            val label = buildLookLabel(stylePrompt)
            val newLook = WardrobeLook(
                id = id,
                label = label,
                stylePrompt = stylePrompt.trim(),
                mood = mood.trim().ifBlank { "normal" },
                filePath = outFile.absolutePath,
                createdAtMs = System.currentTimeMillis()
            )

            val existing = _snapshot.value.looks.filter { File(it.filePath).exists() }
            val updatedList = (listOf(newLook) + existing)
            val pruned = if (updatedList.size > MAX_SAVED_LOOKS) {
                val keep = updatedList.take(MAX_SAVED_LOOKS)
                updatedList.drop(MAX_SAVED_LOOKS).forEach { old ->
                    runCatching { File(old.filePath).delete() }
                }
                keep
            } else {
                updatedList
            }

            val quota = loadQuotaSync()
            val nextQuota = WardrobeDailyState(
                dateKey = todayKey(),
                count = (quota.count + 1).coerceAtMost(DAILY_GENERATION_LIMIT)
            )
            persistLooksSync(pruned)
            persistQuotaSync(nextQuota)

            _snapshot.value = AvatarWardrobeSnapshot(
                looks = pruned,
                generatedToday = nextQuota.count,
                dailyLimit = DAILY_GENERATION_LIMIT,
                activeWardrobeLookId = newLook.id
            )
            newLook
        }
    }

    suspend fun markActiveLook(lookId: String?) = mutex.withLock {
        _snapshot.value = _snapshot.value.copy(activeWardrobeLookId = lookId)
    }

    suspend fun deleteLook(lookId: String): WardrobeLook? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val target = _snapshot.value.looks.firstOrNull { it.id == lookId } ?: return@withContext null
            runCatching { File(target.filePath).delete() }
            val updated = _snapshot.value.looks.filterNot { it.id == lookId }
            persistLooksSync(updated)
            val nextActive = if (_snapshot.value.activeWardrobeLookId == lookId) null else _snapshot.value.activeWardrobeLookId
            _snapshot.value = _snapshot.value.copy(
                looks = updated,
                activeWardrobeLookId = nextActive
            )
            target
        }
    }

    suspend fun findLookByPath(path: String?): WardrobeLook? {
        if (path.isNullOrBlank()) return null
        return mutex.withLock {
            _snapshot.value.looks.firstOrNull { it.filePath == path }
        }
    }

    private fun buildLookLabel(stylePrompt: String): String {
        val cleaned = stylePrompt
            .replace(Regex("^(switch to|change to|wear|put on|give yourself|make yourself|a |an |the )+", RegexOption.IGNORE_CASE), "")
            .trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }.take(3)
        val raw = words.joinToString(" ").ifBlank { "Custom Look" }
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }.take(24)
    }

    fun getFileUri(look: WardrobeLook): Uri = Uri.fromFile(File(look.filePath))
}
