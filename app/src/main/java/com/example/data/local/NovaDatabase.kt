package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ApiProviderEntity::class,
        AiModelEntity::class,
        ChatFolderEntity::class,
        ConversationEntity::class,
        ChatMessageEntity::class,
        PromptTemplateEntity::class,
        UsageLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun apiProviderDao(): ApiProviderDao
    abstract fun aiModelDao(): AiModelDao
    abstract fun chatDao(): ChatDao
    abstract fun promptTemplateDao(): PromptTemplateDao
    abstract fun usageLogDao(): UsageLogDao

    companion object {
        @Volatile
        private var INSTANCE: NovaDatabase? = null

        fun getInstance(context: Context): NovaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaDatabase::class.java,
                    "nova_ai_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
