package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProviderFormat {
    OPENAI_COMPATIBLE,
    GOOGLE_GEMINI,
    ANTHROPIC,
    CUSTOM_REST
}

enum class AuthType {
    BEARER,
    X_API_KEY,
    X_GOOG_API_KEY,
    CUSTOM_HEADER,
    QUERY_PARAM,
    NONE
}

enum class ConnectionStatus {
    UNTESTED,
    CONNECTED,
    ERROR
}

enum class ModelCapability {
    CHAT,
    STREAMING,
    VISION,
    IMAGE_GENERATION,
    TTS,
    STT,
    VIDEO
}

@Entity(tableName = "api_providers")
data class ApiProviderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val format: String = ProviderFormat.OPENAI_COMPATIBLE.name,
    val baseUrl: String,
    val endpointPath: String = "",
    val authType: String = AuthType.BEARER.name,
    val customAuthHeaderName: String = "",
    val encryptedApiKey: String = "",
    val hasStoredKey: Boolean = false,
    val maskedKeyPreview: String = "",
    val customHeadersJson: String = "{}",
    val customParamsJson: String = "{}",
    val status: String = ConnectionStatus.UNTESTED.name,
    val lastLatencyMs: Long? = null,
    val lastErrorMessage: String? = null,
    val lastTestedAt: Long? = null,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ai_models",
    foreignKeys = [
        ForeignKey(
            entity = ApiProviderEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("providerId")]
)
data class AiModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: Long,
    val modelId: String,
    val displayName: String,
    val alias: String = "",
    val vendor: String = "Custom",
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val capabilitiesCsv: String = "CHAT,STREAMING",
    val temperature: Float? = 0.7f,
    val topP: Float? = 1.0f,
    val maxOutputTokens: Int? = 2048,
    val frequencyPenalty: Float? = null,
    val presencePenalty: Float? = null,
    val systemPrompt: String = "",
    val inputPricePer1M: Double? = null,
    val outputPricePer1M: Double? = null
) {
    fun effectiveName(): String = alias.ifBlank { displayName.ifBlank { modelId } }

    fun capabilities(): Set<ModelCapability> = capabilitiesCsv
        .split(",")
        .mapNotNull { token -> runCatching { ModelCapability.valueOf(token.trim()) }.getOrNull() }
        .toSet()

    fun hasCapability(cap: ModelCapability): Boolean = capabilities().contains(cap)
}

@Entity(tableName = "chat_folders")
data class ChatFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#9181FF",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val folderId: Long? = null,
    val selectedModelEntityId: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val modelName: String = "",
    val latencyMs: Long? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val estimatedCostUsd: Double? = null,
    val isError: Boolean = false,
    val attachmentUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "prompt_templates")
data class PromptTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val content: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "usage_logs")
data class UsageLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: Long,
    val providerName: String,
    val modelId: String,
    val modelName: String,
    val featureType: String, // CHAT, ARENA, TOOLBOX, PROMPT
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val estimatedCostUsd: Double? = null,
    val latencyMs: Long,
    val isSuccess: Boolean,
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
