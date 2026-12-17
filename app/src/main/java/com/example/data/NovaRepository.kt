package com.example.data

import android.content.Context
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ChatFolderEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConversationEntity
import com.example.data.local.ModelCapability
import com.example.data.local.NovaDatabase
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.ProviderFormat
import com.example.data.local.UsageLogEntity
import com.example.data.network.AudioResult
import com.example.data.network.ChatCompletionRequest
import com.example.data.network.ConnectionTestResult
import com.example.data.network.ImageGenerationResult
import com.example.data.network.MultiProviderApiClient
import com.example.data.network.StreamEvent
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File

class NovaRepository(private val context: Context) {
    private val db = NovaDatabase.getInstance(context)
    private val providerDao = db.apiProviderDao()
    private val modelDao = db.aiModelDao()
    private val chatDao = db.chatDao()
    private val promptDao = db.promptTemplateDao()
    private val usageDao = db.usageLogDao()
    val settingsRepository = SettingsRepository(context)
    private val apiClient = MultiProviderApiClient()

    val providersFlow: Flow<List<ApiProviderEntity>> = providerDao.observeAll()
    val allModelsFlow: Flow<List<AiModelEntity>> = modelDao.observeAll()
    val enabledModelsFlow: Flow<List<AiModelEntity>> = modelDao.observeEnabled()
    val foldersFlow: Flow<List<ChatFolderEntity>> = chatDao.observeFolders()
    val conversationsFlow: Flow<List<ConversationEntity>> = chatDao.observeAllConversations()
    val promptsFlow: Flow<List<PromptTemplateEntity>> = promptDao.observeAll()
    val usageLogsFlow: Flow<List<UsageLogEntity>> = usageDao.observeAll()
    val settingsFlow: Flow<AppSettings> = settingsRepository.settingsFlow

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun ensureStarterPrompts() {
        if (promptDao.count() > 0) return
        val defaults = listOf(
            PromptTemplateEntity(
                title = "تحلیل و بازبینی کد",
                category = "Coding",
                content = "این قطعه کد به زبان {{language}} را از نظر باگ‌ها، امنیت، کارایی و خوانایی بررسی کن و نسخه بهینه‌شده را ارائه بده:\n\n```{{language}}\n{{code}}\n```",
                isFavorite = true
            ),
            PromptTemplateEntity(
                title = "خلاصه‌سازی اجرایی",
                category = "Writing",
                content = "متن زیر را به صورت دقیق، ساختاریافته و در {{points}} نکته کلیدی به زبان {{language}} خلاصه کن:\n\n{{text}}",
                isFavorite = true
            ),
            PromptTemplateEntity(
                title = "معمار پرامپت حرفه‌ای",
                category = "Productivity",
                content = "برای هدف زیر یک پرامپت سیستم حرفه‌ای با نقش، محدودیت‌ها، فرمت خروجی و مثال طراحی کن:\nهدف: {{goal}}",
                isFavorite = false
            )
        )
        promptDao.insertAll(defaults)
    }

    suspend fun saveProvider(
        existingId: Long?,
        name: String,
        format: ProviderFormat,
        baseUrl: String,
        endpointPath: String,
        authType: String,
        customAuthHeaderName: String,
        plainApiKeyInput: String?,
        keepExistingKey: Boolean,
        customHeadersJson: String,
        customParamsJson: String,
        manualModelsCsv: String,
        isEnabled: Boolean
    ): Long {
        val existing = existingId?.let { providerDao.getById(it) }
        val finalEncryptedKey: String
        val hasKey: Boolean
        val masked: String

        if (!plainApiKeyInput.isNullOrBlank()) {
            finalEncryptedKey = CryptoManager.encrypt(plainApiKeyInput.trim())
            hasKey = finalEncryptedKey.isNotEmpty()
            masked = CryptoManager.maskKey(plainApiKeyInput.trim())
        } else if (keepExistingKey && existing != null) {
            finalEncryptedKey = existing.encryptedApiKey
            hasKey = existing.hasStoredKey
            masked = existing.maskedKeyPreview
        } else {
            finalEncryptedKey = ""
            hasKey = false
            masked = ""
        }

        val entity = ApiProviderEntity(
            id = existing?.id ?: 0L,
            name = name.trim(),
            format = format.name,
            baseUrl = baseUrl.trim(),
            endpointPath = endpointPath.trim(),
            authType = authType,
            customAuthHeaderName = customAuthHeaderName.trim(),
            encryptedApiKey = finalEncryptedKey,
            hasStoredKey = hasKey,
            maskedKeyPreview = masked,
            customHeadersJson = customHeadersJson.ifBlank { "{}" },
            customParamsJson = customParamsJson.ifBlank { "{}" },
            status = existing?.status ?: ConnectionStatus.UNTESTED.name,
            lastLatencyMs = existing?.lastLatencyMs,
            lastErrorMessage = existing?.lastErrorMessage,
            lastTestedAt = existing?.lastTestedAt,
            isEnabled = isEnabled,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        val savedId = providerDao.insert(entity)

        // Add any manual models specified
        val manualIds = manualModelsCsv.split(",", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (manualIds.isNotEmpty()) {
            val existingModels = modelDao.getByProviderId(savedId).associateBy { it.modelId }
            val hasDefault = modelDao.observeAll().first().any { it.isDefault }
            val toInsert = manualIds.mapIndexedNotNull { index, modelId ->
                if (existingModels.containsKey(modelId)) null
                else AiModelEntity(
                    providerId = savedId,
                    modelId = modelId,
                    displayName = modelId,
                    vendor = name.trim(),
                    isEnabled = true,
                    isDefault = !hasDefault && index == 0,
                    capabilitiesCsv = if (format == ProviderFormat.CUSTOM_REST) {
                        "CHAT"
                    } else {
                        "CHAT,STREAMING"
                    }
                )
            }
            if (toInsert.isNotEmpty()) modelDao.insertAll(toInsert)
        }
        return savedId
    }

    suspend fun removeProviderKey(providerId: Long) {
        val provider = providerDao.getById(providerId) ?: return
        providerDao.update(
            provider.copy(
                encryptedApiKey = "",
                hasStoredKey = false,
                maskedKeyPreview = "",
                status = ConnectionStatus.UNTESTED.name
            )
        )
    }

    suspend fun toggleProviderEnabled(provider: ApiProviderEntity) {
        providerDao.update(provider.copy(isEnabled = !provider.isEnabled))
    }

    suspend fun deleteProvider(providerId: Long) {
        providerDao.deleteById(providerId)
    }

    suspend fun wipeAllApiKeys() {
        providerDao.wipeAllKeys()
    }

    suspend fun testProviderConnection(providerId: Long): ConnectionTestResult {
        val provider = providerDao.getById(providerId)
            ?: return ConnectionTestResult(false, 0L, "Provider not found")
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        val result = apiClient.testConnection(provider, key, settings.requestTimeoutSec)

        providerDao.update(
            provider.copy(
                status = if (result.success) ConnectionStatus.CONNECTED.name else ConnectionStatus.ERROR.name,
                lastLatencyMs = result.latencyMs,
                lastErrorMessage = if (result.success) null else result.message,
                lastTestedAt = System.currentTimeMillis()
            )
        )

        if (result.success && result.discoveredModels.isNotEmpty()) {
            syncDiscoveredModels(providerId, result.discoveredModels)
        }
        return result
    }

    suspend fun fetchModelsForProvider(providerId: Long): Result<Int> {
        val provider = providerDao.getById(providerId)
            ?: return Result.failure(IllegalStateException("Provider not found"))
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        val res = apiClient.fetchModels(provider, key, settings.requestTimeoutSec)
        return res.map { list ->
            syncDiscoveredModels(providerId, list)
            providerDao.update(
                provider.copy(
                    status = ConnectionStatus.CONNECTED.name,
                    lastErrorMessage = null,
                    lastTestedAt = System.currentTimeMillis()
                )
            )
            list.size
        }.onFailure { err ->
            providerDao.update(
                provider.copy(
                    status = ConnectionStatus.ERROR.name,
                    lastErrorMessage = err.message,
                    lastTestedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun syncDiscoveredModels(
        providerId: Long,
        discovered: List<com.example.data.network.DiscoveredModelInfo>
    ) {
        val existingMap = modelDao.getByProviderId(providerId).associateBy { it.modelId }
        val anyDefault = modelDao.observeAll().first().any { it.isDefault }
        val entities = discovered.mapIndexed { index, info ->
            val prev = existingMap[info.modelId]
            val capsCsv = info.capabilities.joinToString(",") { it.name }
            prev?.copy(
                displayName = info.displayName,
                vendor = info.vendor,
                capabilitiesCsv = capsCsv
            ) ?: AiModelEntity(
                providerId = providerId,
                modelId = info.modelId,
                displayName = info.displayName,
                vendor = info.vendor,
                isEnabled = true,
                isDefault = !anyDefault && index == 0 && info.capabilities.contains(ModelCapability.CHAT),
                capabilitiesCsv = capsCsv
            )
        }
        modelDao.insertAll(entities)
    }

    suspend fun addManualModel(
        providerId: Long,
        modelId: String,
        alias: String,
        capabilities: Set<ModelCapability>
    ) {
        val provider = providerDao.getById(providerId) ?: return
        val anyDefault = modelDao.observeAll().first().any { it.isDefault }
        modelDao.insert(
            AiModelEntity(
                providerId = providerId,
                modelId = modelId.trim(),
                displayName = modelId.trim(),
                alias = alias.trim(),
                vendor = provider.name,
                isEnabled = true,
                isDefault = !anyDefault,
                capabilitiesCsv = capabilities.joinToString(",") { it.name }.ifBlank { "CHAT,STREAMING" }
            )
        )
    }

    suspend fun updateModel(model: AiModelEntity) = modelDao.update(model)

    suspend fun setDefaultModel(modelId: Long) = modelDao.setDefaultModel(modelId)

    suspend fun deleteModel(modelId: Long) = modelDao.deleteById(modelId)

    suspend fun checkRateLimit(): Boolean {
        val settings = settingsFlow.first()
        val now = System.currentTimeMillis()
        val dayAgo = now - 24L * 60L * 60L * 1000L
        val minuteAgo = now - 60L * 1000L
        val dailyCount = usageDao.countRequestsSince(dayAgo)
        val minuteCount = usageDao.countRequestsSince(minuteAgo)
        return dailyCount < settings.dailyRequestLimit && minuteCount < settings.perMinuteLimit
    }

    suspend fun streamModelCompletion(
        model: AiModelEntity,
        turns: List<com.example.data.network.ChatTurn>,
        featureType: String,
        overrideSystemPrompt: String? = null
    ): Flow<StreamEvent>? {
        val provider = providerDao.getById(model.providerId) ?: return null
        if (!provider.isEnabled) return null
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        return apiClient.streamChat(
            provider = provider,
            apiKey = key,
            request = ChatCompletionRequest(
                model = model,
                turns = turns,
                overrideSystemPrompt = overrideSystemPrompt
            ),
            timeoutSec = settings.requestTimeoutSec
        )
    }

    suspend fun generateImageWithModel(model: AiModelEntity, prompt: String): ImageGenerationResult {
        val provider = providerDao.getById(model.providerId)
            ?: return ImageGenerationResult(error = "Provider not found")
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        val result = apiClient.generateImage(provider, key, model.modelId, prompt, settings.requestTimeoutSec)
        recordUsage(
            provider = provider,
            model = model,
            featureType = "TOOLBOX_IMAGE",
            inputTokens = null,
            outputTokens = null,
            latencyMs = result.latencyMs,
            isSuccess = result.error == null,
            errorMessage = result.error
        )
        return result
    }

    suspend fun generateSpeechWithModel(model: AiModelEntity, text: String): AudioResult {
        val provider = providerDao.getById(model.providerId)
            ?: return AudioResult(error = "Provider not found")
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        val result = apiClient.textToSpeech(provider, key, model.modelId, text, context.cacheDir, settings.requestTimeoutSec)
        recordUsage(
            provider = provider,
            model = model,
            featureType = "TOOLBOX_TTS",
            inputTokens = null,
            outputTokens = null,
            latencyMs = result.latencyMs,
            isSuccess = result.error == null,
            errorMessage = result.error
        )
        return result
    }

    suspend fun transcribeAudioWithModel(model: AiModelEntity, audioFile: File): AudioResult {
        val provider = providerDao.getById(model.providerId)
            ?: return AudioResult(error = "Provider not found")
        val settings = settingsFlow.first()
        val key = CryptoManager.decrypt(provider.encryptedApiKey)
        val result = apiClient.transcribeAudio(provider, key, model.modelId, audioFile, settings.requestTimeoutSec)
        recordUsage(
            provider = provider,
            model = model,
            featureType = "TOOLBOX_STT",
            inputTokens = null,
            outputTokens = null,
            latencyMs = result.latencyMs,
            isSuccess = result.error == null,
            errorMessage = result.error
        )
        return result
    }

    suspend fun recordUsage(
        provider: ApiProviderEntity? = null,
        model: AiModelEntity,
        featureType: String,
        inputTokens: Int?,
        outputTokens: Int?,
        latencyMs: Long,
        isSuccess: Boolean,
        errorMessage: String?
    ) {
        val resolvedProvider = provider ?: providerDao.getById(model.providerId)
        val cost = calculateEstimatedCost(model, inputTokens, outputTokens)
        usageDao.insert(
            UsageLogEntity(
                providerId = model.providerId,
                providerName = resolvedProvider?.name ?: model.vendor,
                modelId = model.modelId,
                modelName = model.effectiveName(),
                featureType = featureType,
                inputTokens = inputTokens,
                outputTokens = outputTokens,
                estimatedCostUsd = cost,
                latencyMs = latencyMs,
                isSuccess = isSuccess,
                errorMessage = errorMessage
            )
        )
    }

    fun calculateEstimatedCost(model: AiModelEntity, inputTokens: Int?, outputTokens: Int?): Double? {
        val inPrice = model.inputPricePer1M
        val outPrice = model.outputPricePer1M
        if (inPrice == null && outPrice == null) return null
        if (inputTokens == null && outputTokens == null) return null
        val inCost = ((inputTokens ?: 0) / 1_000_000.0) * (inPrice ?: 0.0)
        val outCost = ((outputTokens ?: 0) / 1_000_000.0) * (outPrice ?: 0.0)
        return inCost + outCost
    }

    // Chat & Folder management
    suspend fun createFolder(name: String, colorHex: String = "#9181FF"): Long =
        chatDao.insertFolder(ChatFolderEntity(name = name.trim(), colorHex = colorHex))

    suspend fun deleteFolder(folderId: Long) = chatDao.deleteFolder(folderId)

    suspend fun createConversation(title: String, folderId: Long? = null, modelId: Long? = null): Long =
        chatDao.insertConversation(
            ConversationEntity(
                title = title,
                folderId = folderId,
                selectedModelEntityId = modelId
            )
        )

    suspend fun updateConversation(conversation: ConversationEntity) =
        chatDao.updateConversation(conversation.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteConversation(id: Long) = chatDao.deleteConversation(id)

    suspend fun clearAllConversations() = chatDao.clearAllConversations()

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun insertMessage(message: ChatMessageEntity): Long = chatDao.insertMessage(message)

    suspend fun updateMessage(message: ChatMessageEntity) = chatDao.updateMessage(message)

    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long) =
        chatDao.deleteMessagesFrom(conversationId, fromMessageId)

    // Prompts
    suspend fun savePrompt(prompt: PromptTemplateEntity): Long = promptDao.insert(prompt)

    suspend fun updatePrompt(prompt: PromptTemplateEntity) = promptDao.update(prompt)

    suspend fun deletePrompt(id: Long) = promptDao.deleteById(id)

    // Analytics
    suspend fun clearUsageLogs() = usageDao.clearAll()
}
