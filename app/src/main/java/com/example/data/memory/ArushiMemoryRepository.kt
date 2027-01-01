package com.example.data.memory

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ArushiMemoryRepository(context: Context) {

    private val dao = ArushiDatabase.getInstance(context).memoryDao()
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private var activeSessionId: String = newSessionId()
    private var activeUserMessageId: Long? = null
    private var activeArushiMessageId: Long? = null
    private var lastUserSnippet: String = ""
    private var lastArushiSnippet: String = ""
    private var lastArushiEmotion: String = "normal"
    private var lastStreamPersistMs: Long = 0L

    val recentMessagesFlow: Flow<List<ConversationMessageEntity>> =
        dao.observeRecentMessages(150).map { it.reversed() }

    val allFactsFlow: Flow<List<MemoryFactEntity>> = dao.observeAllFacts()

    val savedUserNameFlow: Flow<String?> = allFactsFlow.map { facts ->
        facts.firstOrNull { it.factKey == "user_name" }?.factValue?.takeIf { it.isNotBlank() }
    }

    val lastLeftOffFlow: Flow<String?> = allFactsFlow.map { facts ->
        facts.firstOrNull { it.factKey == "last_left_off" }?.factValue?.takeIf { it.isNotBlank() }
    }

    fun getActiveSessionId(): String = activeSessionId

    fun startNewSession(): String {
        val id = newSessionId()
        activeSessionId = id
        activeUserMessageId = null
        activeArushiMessageId = null
        lastStreamPersistMs = 0L
        return id
    }

    fun resumeSession(sessionId: String): String {
        val cleaned = sessionId.trim()
        if (cleaned.isEmpty()) return activeSessionId
        activeSessionId = cleaned
        activeUserMessageId = null
        activeArushiMessageId = null
        lastStreamPersistMs = 0L
        return cleaned
    }

    fun recordUserUtterance(fullText: String) {
        val cleaned = fullText.trim()
        if (cleaned.isEmpty()) return
        lastUserSnippet = cleaned

        val nowTick = System.currentTimeMillis()
        if (activeUserMessageId != null && (nowTick - lastStreamPersistMs) < 550L) {
            return
        }
        lastStreamPersistMs = nowTick

        writeScope.launch {
            writeMutex.withLock {
                val now = System.currentTimeMillis()
                val latest = lastUserSnippet.ifBlank { cleaned }
                extractHeuristicMemories(latest, now)

                val existingId = activeUserMessageId
                if (existingId != null) {
                    dao.updateMessage(existingId, latest, emotion = null, timestamp = now)
                } else {
                    activeArushiMessageId = null
                    activeUserMessageId = dao.insertMessage(
                        ConversationMessageEntity(
                            sessionId = activeSessionId,
                            role = "user",
                            text = latest,
                            timestamp = now
                        )
                    )
                }
                updateLastLeftOffLocked(now)
            }
        }
    }

    fun recordArushiResponse(
        fullText: String,
        emotionName: String
    ) {
        val cleaned = fullText.trim()
        if (cleaned.isEmpty()) return
        lastArushiSnippet = cleaned
        lastArushiEmotion = emotionName

        val nowTick = System.currentTimeMillis()
        if (activeArushiMessageId != null && (nowTick - lastStreamPersistMs) < 600L) {
            return
        }
        lastStreamPersistMs = nowTick

        writeScope.launch {
            writeMutex.withLock {
                val now = System.currentTimeMillis()
                val latest = lastArushiSnippet.ifBlank { cleaned }
                // Once Arushi responds, the previous user utterance is finalized
                activeUserMessageId = null

                val existingId = activeArushiMessageId
                if (existingId != null) {
                    dao.updateMessage(existingId, latest, emotion = lastArushiEmotion, timestamp = now)
                } else {
                    activeArushiMessageId = dao.insertMessage(
                        ConversationMessageEntity(
                            sessionId = activeSessionId,
                            role = "arushi",
                            text = latest,
                            emotion = lastArushiEmotion,
                            timestamp = now
                        )
                    )
                }
                updateLastLeftOffLocked(now)
            }
        }
    }

    fun finalizeCurrentTurn() {
        val finalUser = lastUserSnippet
        val finalArushi = lastArushiSnippet
        val finalEmotion = lastArushiEmotion
        lastStreamPersistMs = 0L
        writeScope.launch {
            writeMutex.withLock {
                val now = System.currentTimeMillis()
                if (finalUser.isNotBlank() && activeUserMessageId != null) {
                    dao.updateMessage(activeUserMessageId!!, finalUser, emotion = null, timestamp = now)
                }
                if (finalArushi.isNotBlank()) {
                    val existingId = activeArushiMessageId
                    if (existingId != null) {
                        dao.updateMessage(existingId, finalArushi, emotion = finalEmotion, timestamp = now)
                    } else {
                        dao.insertMessage(
                            ConversationMessageEntity(
                                sessionId = activeSessionId,
                                role = "arushi",
                                text = finalArushi,
                                emotion = finalEmotion,
                                timestamp = now
                            )
                        )
                    }
                }
                activeUserMessageId = null
                activeArushiMessageId = null
                updateLastLeftOffLocked(now)
            }
        }
    }

    fun recordAttachmentEvent(fileName: String, kindLabel: String) {
        writeScope.launch {
            writeMutex.withLock {
                val now = System.currentTimeMillis()
                val text = "Shared $kindLabel: $fileName"
                activeUserMessageId = null
                activeArushiMessageId = null
                dao.insertMessage(
                    ConversationMessageEntity(
                        sessionId = activeSessionId,
                        role = "attachment",
                        text = text,
                        attachmentName = fileName,
                        timestamp = now
                    )
                )
                dao.upsertFact(
                    MemoryFactEntity(
                        factKey = "last_shared_file",
                        category = "last_context",
                        factValue = "$kindLabel ($fileName)",
                        updatedAt = now
                    )
                )
            }
        }
    }

    fun recordDeviceActionEvent(toolName: String, summary: String) {
        writeScope.launch {
            writeMutex.withLock {
                val now = System.currentTimeMillis()
                dao.insertMessage(
                    ConversationMessageEntity(
                        sessionId = activeSessionId,
                        role = "action",
                        text = "$toolName: $summary",
                        timestamp = now
                    )
                )
            }
        }
    }

    suspend fun saveMemoryFact(keyRaw: String, categoryRaw: String, valueRaw: String) {
        val normalizedKey = keyRaw.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .ifBlank { "fact_${System.currentTimeMillis()}" }
        val category = categoryRaw.trim().lowercase(Locale.US).ifBlank { "fact" }
        val value = valueRaw.trim()
        if (value.isEmpty()) return

        writeMutex.withLock {
            dao.upsertFact(
                MemoryFactEntity(
                    factKey = normalizedKey,
                    category = category,
                    factValue = value,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteFact(factKey: String) {
        writeMutex.withLock {
            dao.deleteFact(factKey)
        }
    }

    suspend fun clearAllMemoryAndHistory() {
        writeMutex.withLock {
            activeUserMessageId = null
            activeArushiMessageId = null
            lastUserSnippet = ""
            lastArushiSnippet = ""
            dao.clearAllMessages()
            dao.clearAllFacts()
        }
    }

    suspend fun buildDynamicSystemPrompt(baseSystemPrompt: String): String {
        val facts = dao.getAllFactsOnce()
        val recentMessages = dao.getRecentMessagesOnce(24).reversed()

        if (facts.isEmpty() && recentMessages.isEmpty()) {
            return baseSystemPrompt
        }

        val timeFormatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        val sb = StringBuilder(baseSystemPrompt)
        sb.append("\n\n=== PERSISTENT USER MEMORY & CONVERSATION HISTORY (DO NOT FORGET) ===\n")

        val profileFacts = facts.filter { it.factKey != "last_left_off" }
        if (profileFacts.isNotEmpty()) {
            sb.append("Remembered User Facts & Preferences:\n")
            profileFacts.take(30).forEach { fact ->
                sb.append("- [${fact.category}] ${fact.factKey}: ${fact.factValue}\n")
            }
        }

        val lastLeftOff = facts.firstOrNull { it.factKey == "last_left_off" }?.factValue
        if (!lastLeftOff.isNullOrBlank()) {
            sb.append("\nWhere You & User Last Left Off:\n")
            sb.append(lastLeftOff).append("\n")
        }

        if (recentMessages.isNotEmpty()) {
            sb.append("\nRecent Conversation Transcript (oldest to newest):\n")
            recentMessages.forEach { msg ->
                val timeLabel = timeFormatter.format(Date(msg.timestamp))
                val speaker = when (msg.role) {
                    "user" -> "User"
                    "arushi", "yhwach" -> "Arushi"
                    "attachment" -> "Shared File"
                    "action" -> "Action"
                    else -> msg.role
                }
                sb.append("[$timeLabel] $speaker: ${msg.text.take(260)}\n")
            }
        }

        sb.append(
            "\nMEMORY CONTINUITY INSTRUCTIONS:\n" +
                "- You ALREADY remember all facts, the user's name, tasks, and the conversation above across app restarts.\n" +
                "- If the user reconnects after closing or leaving the app and asks 'hum kahan the?', 'maine kya kaha tha?', 'mera naam kya hai?', or continues an earlier topic, continue seamlessly from where you left off.\n" +
                "- Whenever the user tells you their name, city, job, preferences, plans, tasks, or says 'remember this' / 'yaad rakhna', call saveMemory(key, category, value) immediately.\n"
        )
        return sb.toString()
    }

    private suspend fun updateLastLeftOffLocked(now: Long) {
        if (lastUserSnippet.isBlank() && lastArushiSnippet.isBlank()) return
        val summary = buildString {
            if (lastUserSnippet.isNotBlank()) {
                append("User last said: \"").append(lastUserSnippet.take(180)).append("\"")
            }
            if (lastArushiSnippet.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append("Arushi replied: \"").append(lastArushiSnippet.take(180)).append("\"")
            }
        }
        dao.upsertFact(
            MemoryFactEntity(
                factKey = "last_left_off",
                category = "last_context",
                factValue = summary,
                updatedAt = now
            )
        )
    }

    private suspend fun extractHeuristicMemories(utterance: String, now: Long) {
        val namePatterns = listOf(
            Regex("(?:my name is|i am|call me)\\s+([A-Za-z][A-Za-z\\s]{1,28})", RegexOption.IGNORE_CASE),
            Regex("(?:mera naam|mera name|mujhe|main)\\s+([A-Za-z\\u0900-\\u097F\\u0600-\\u06FF]+)\\s+(?:hai|hoon|bolte|kehte|bulao)", RegexOption.IGNORE_CASE)
        )
        for (pattern in namePatterns) {
            val match = pattern.find(utterance)
            val candidate = match?.groupValues?.getOrNull(1)?.trim()
                ?.split(" ")?.take(2)?.joinToString(" ")
                ?.trim()
            if (!candidate.isNullOrBlank() && candidate.length in 2..30) {
                val lower = candidate.lowercase(Locale.US)
                if (lower !in setOf("a", "an", "the", "good", "fine", "ready", "here", "back", "late", "sorry")) {
                    dao.upsertFact(
                        MemoryFactEntity(
                            factKey = "user_name",
                            category = "profile",
                            factValue = candidate,
                            updatedAt = now
                        )
                    )
                    break
                }
            }
        }
    }

    private fun newSessionId(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    }
}
