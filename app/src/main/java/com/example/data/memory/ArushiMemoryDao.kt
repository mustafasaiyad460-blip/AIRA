package com.example.data.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArushiMemoryDao {

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecentMessages(limit: Int = 150): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessagesOnce(limit: Int = 24): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity): Long

    @Query("UPDATE conversation_messages SET text = :text, emotion = :emotion, timestamp = :timestamp WHERE id = :id")
    suspend fun updateMessage(id: Long, text: String, emotion: String?, timestamp: Long)

    @Query("DELETE FROM conversation_messages")
    suspend fun clearAllMessages()

    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
    fun observeAllFacts(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY updatedAt DESC")
    suspend fun getAllFactsOnce(): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFact(fact: MemoryFactEntity)

    @Query("DELETE FROM memory_facts WHERE factKey = :factKey")
    suspend fun deleteFact(factKey: String)

    @Query("DELETE FROM memory_facts")
    suspend fun clearAllFacts()
}
