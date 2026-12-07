package com.example.data.memory

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: String,
    val role: String, // "user", "arushi", "attachment", "action"
    val text: String,
    val emotion: String? = null,
    val attachmentName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey val factKey: String,
    val category: String, // "profile", "preference", "task", "last_context", "fact"
    val factValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)
