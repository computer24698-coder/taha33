package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApiProviderDao {
    @Query("SELECT * FROM api_providers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ApiProviderEntity>>

    @Query("SELECT * FROM api_providers WHERE id = :id")
    suspend fun getById(id: Long): ApiProviderEntity?

    @Query("SELECT * FROM api_providers")
    suspend fun getAllOnce(): List<ApiProviderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(provider: ApiProviderEntity): Long

    @Update
    suspend fun update(provider: ApiProviderEntity)

    @Query("DELETE FROM api_providers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE api_providers SET encryptedApiKey = '', hasStoredKey = 0, maskedKeyPreview = '', status = 'UNTESTED'")
    suspend fun wipeAllKeys()
}

@Dao
interface AiModelDao {
    @Query("SELECT * FROM ai_models ORDER BY isDefault DESC, displayName ASC")
    fun observeAll(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models WHERE isEnabled = 1 ORDER BY isDefault DESC, displayName ASC")
    fun observeEnabled(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models WHERE providerId = :providerId")
    suspend fun getByProviderId(providerId: Long): List<AiModelEntity>

    @Query("SELECT * FROM ai_models WHERE id = :id")
    suspend fun getById(id: Long): AiModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(model: AiModelEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(models: List<AiModelEntity>)

    @Update
    suspend fun update(model: AiModelEntity)

    @Query("UPDATE ai_models SET isDefault = CASE WHEN id = :modelId THEN 1 ELSE 0 END")
    suspend fun setDefaultModel(modelId: Long)

    @Query("DELETE FROM ai_models WHERE providerId = :providerId AND modelId NOT IN (:keepModelIds)")
    suspend fun deleteMissingForProvider(providerId: Long, keepModelIds: List<String>)

    @Query("DELETE FROM ai_models WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_folders ORDER BY name ASC")
    fun observeFolders(): Flow<List<ChatFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: ChatFolderEntity): Long

    @Query("DELETE FROM chat_folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationById(id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun clearAllConversations()

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId AND id >= :fromMessageId")
    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long)
}

@Dao
interface PromptTemplateDao {
    @Query("SELECT * FROM prompt_templates ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAll(): Flow<List<PromptTemplateEntity>>

    @Query("SELECT COUNT(*) FROM prompt_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(prompt: PromptTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(prompts: List<PromptTemplateEntity>)

    @Update
    suspend fun update(prompt: PromptTemplateEntity)

    @Query("DELETE FROM prompt_templates WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface UsageLogDao {
    @Query("SELECT * FROM usage_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<UsageLogEntity>>

    @Query("SELECT COUNT(*) FROM usage_logs WHERE timestamp >= :sinceTimestamp")
    suspend fun countRequestsSince(sinceTimestamp: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: UsageLogEntity): Long

    @Query("DELETE FROM usage_logs")
    suspend fun clearAll()
}
