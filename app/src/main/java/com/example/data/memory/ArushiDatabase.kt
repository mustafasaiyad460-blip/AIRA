package com.example.data.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ConversationMessageEntity::class, MemoryFactEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ArushiDatabase : RoomDatabase() {
    abstract fun memoryDao(): ArushiMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: ArushiDatabase? = null

        fun getInstance(context: Context): ArushiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArushiDatabase::class.java,
                    "arushi_memory.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
