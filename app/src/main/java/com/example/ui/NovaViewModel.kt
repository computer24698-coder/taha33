package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NovaRepository
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ChatFolderEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.ModelCapability
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.ProviderFormat
import com.example.data.local.UsageLogEntity
import com.example.data.network.ChatTurn
import com.example.data.network.ConnectionTestResult
import com.example.data.network.StreamEvent
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class ArenaColumnState(
    val model: AiModelEntity,
    val providerName: String,
    val output: String = "",
    val isStreaming: Boolean = false,
    val latencyMs: Long? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val errorMessage: String? = null,
    val isBest: Boolean = false,
    val critiqueOutput: String? = null,
    val isCritiquing: Boolean = false
)

enum class ToolboxAction(
    val isTextTool: Boolean = true,
    val isCodeTool: Boolean = false,
    val isFileTool: Boolean = false,
    val isMediaTool: Boolean = false,
    val requiredCapability: ModelCapability = ModelCapability.CHAT
) {
    GENERATE_TEXT,
    SUMMARIZE,
    TRANSLATE,
    PROOFREAD,
    BRAINSTORM,
    REWRITE_TONE,
    PROMPT_ENGINEER,
    CODE_ASSISTANT(isTextTool = false, isCodeTool = true),
    CODE_EXPLAIN(isTextTool = false, isCodeTool = true),
    CODE_DEBUG(isTextTool = false, isCodeTool = true),
    FILE_ANALYZE(isTextTool = false, isFileTool = true),
    FILE_EXTRACT(isTextTool = false, isFileTool = true),
    IMAGE_GEN(isTextTool = false, isMediaTool = true, requiredCapability = ModelCapability.IMAGE_GENERATION),
    IMAGE_ANALYZE(isTextTool = false, isMediaTool = true, requiredCapability = ModelCapability.VISION),
    TEXT_TO_SPEECH(isTextTool = false, isMediaTool = true, requiredCapability = ModelCapability.TTS),
    SPEECH_TO_TEXT(isTextTool = false, isMediaTool = true, requiredCapability = ModelCapability.STT),
    VIDEO_PROCESS(isTextTool = false, isMediaTool = true, requiredCapability = ModelCapability.VIDEO)
}

data class ToolboxUiState(
    val selectedTool: ToolboxAction = ToolboxAction.GENERATE_TEXT,
    val inputText: String = "",
    val targetLanguage: String = "Persian",
    val toneStyle: String = "Professional",
    val attachedFileName: String? = null,
    val attachedFileContent: String? = null,
    val attachedImageUri: String? = null,
    val attachedAudioFile: File? = null,
    val outputText: String = "",
    val generatedImageBytes: ByteArray? = null,
    val generatedImageUrl: String? = null,
    val generatedAudioFile: File? = null,
    val isRunning: Boolean = false,
    val isPlayingAudio: Boolean = false,
    val errorMessage: String? = null
)

class NovaViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = NovaRepository(application)

    val settings: StateFlow<AppSettings> = repo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val providers: StateFlow<List<ApiProviderEntity>> = repo.providersFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allModels: StateFlow<List<AiModelEntity>> = repo.allModelsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val enabledModels: StateFlow<List<AiModelEntity>> = combine(
        repo.enabledModelsFlow,
        repo.providersFlow
    ) { models, provs ->
        val enabledProvIds = provs.filter { it.isEnabled }.map { it.id }.toSet()
        models.filter { it.providerId in enabledProvIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<ChatFolderEntity>> = repo.foldersFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val conversations: StateFlow<List<ConversationEntity>> = repo.conversationsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val prompts: StateFlow<List<PromptTemplateEntity>> = repo.promptsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val usageLogs: StateFlow<List<UsageLogEntity>> = repo.usageLogsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // Active Chat State
    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repo.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedChatModelId = MutableStateFlow<Long?>(null)
    val selectedChatModelId: StateFlow<Long?> = _selectedChatModelId.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _streamingContent = MutableStateFlow("")
    val streamingContent: StateFlow<String> = _streamingContent.asStateFlow()

    private val _pendingChatImageUri = MutableStateFlow<String?>(null)
    val pendingChatImageUri: StateFlow<String?> = _pendingChatImageUri.asStateFlow()

    private val _uiFeedback = MutableStateFlow<String?>(null)
    val uiFeedback: StateFlow<String?> = _uiFeedback.asStateFlow()

    // Provider testing / fetching state
    private val _testingProviderIds = MutableStateFlow<Set<Long>>(emptySet())
    val testingProviderIds: StateFlow<Set<Long>> = _testingProviderIds.asStateFlow()

    private val _fetchingProviderIds = MutableStateFlow<Set<Long>>(emptySet())
    val fetchingProviderIds: StateFlow<Set<Long>> = _fetchingProviderIds.asStateFlow()

    // Arena State
    private val _arenaSelectedModelIds = MutableStateFlow<List<Long>>(emptyList())
    val arenaSelectedModelIds: StateFlow<List<Long>> = _arenaSelectedModelIds.asStateFlow()

    private val _arenaColumns = MutableStateFlow<List<ArenaColumnState>>(emptyList())
    val arenaColumns: StateFlow<List<ArenaColumnState>> = _arenaColumns.asStateFlow()

    // Toolbox State
    private val _toolboxState = MutableStateFlow(ToolboxUiState())
    val toolboxState: StateFlow<ToolboxUiState> = _toolboxState.asStateFlow()

    private var chatStreamJob: Job? = null
    private var toolboxStreamJob: Job? = null
    private val arenaJobs = mutableListOf<Job>()
    private var mediaPlayer: MediaPlayer? = null

    init {
        viewModelScope.launch {
            repo.ensureStarterPrompts()
        }
        viewModelScope.launch {
            enabledModels.collect { list ->
                if (_selectedChatModelId.value == null || list.none { it.id == _selectedChatModelId.value }) {
                    _selectedChatModelId.value = list.firstOrNull { it.isDefault }?.id ?: list.firstOrNull()?.id
                }
            }
        }
    }

    fun consumeFeedback() {
        _uiFeedback.value = null
    }

    fun showFeedback(message: String) {
        _uiFeedback.value = message
    }

    // Settings
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { repo.settingsRepository.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { repo.settingsRepository.setLanguage(lang) }
    fun setTimeoutSec(sec: Int) = viewModelScope.launch { repo.settingsRepository.setTimeoutSec(sec) }
    fun setDailyLimit(limit: Int) = viewModelScope.launch { repo.settingsRepository.setDailyLimit(limit) }
    fun setPerMinuteLimit(limit: Int) = viewModelScope.launch { repo.settingsRepository.setPerMinuteLimit(limit) }

    fun wipeAllApiKeys(doneMsg: String) = viewModelScope.launch {
        repo.wipeAllApiKeys()
        _uiFeedback.value = doneMsg
    }

    fun clearChatHistory(doneMsg: String) = viewModelScope.launch {
        repo.clearAllConversations()
        _activeConversationId.value = null
        _uiFeedback.value = doneMsg
    }

    fun clearUsageLogs(doneMsg: String) = viewModelScope.launch {
        repo.clearUsageLogs()
        _uiFeedback.value = doneMsg
    }

    // API Manager
    fun saveProvider(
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
        isEnabled: Boolean,
        onDone: () -> Unit
    ) = viewModelScope.launch {
        repo.saveProvider(
            existingId = existingId,
            name = name,
            format = format,
            baseUrl = baseUrl,
            endpointPath = endpointPath,
            authType = authType,
            customAuthHeaderName = customAuthHeaderName,
            plainApiKeyInput = plainApiKeyInput,
            keepExistingKey = keepExistingKey,
            customHeadersJson = customHeadersJson,
            customParamsJson = customParamsJson,
            manualModelsCsv = manualModelsCsv,
            isEnabled = isEnabled
        )
        onDone()
    }

    fun removeProviderKey(providerId: Long) = viewModelScope.launch {
        repo.removeProviderKey(providerId)
    }

    fun toggleProviderEnabled(provider: ApiProviderEntity) = viewModelScope.launch {
        repo.toggleProviderEnabled(provider)
    }

    fun deleteProvider(providerId: Long) = viewModelScope.launch {
        repo.deleteProvider(providerId)
    }

    fun testProvider(providerId: Long, onResult: (ConnectionTestResult) -> Unit = {}) = viewModelScope.launch {
        _testingProviderIds.update { it + providerId }
        val result = repo.testProviderConnection(providerId)
        _testingProviderIds.update { it - providerId }
        _uiFeedback.value = if (result.success) result.message else result.message
        onResult(result)
    }

    fun fetchModels(providerId: Long) = viewModelScope.launch {
        _fetchingProviderIds.update { it + providerId }
        val res = repo.fetchModelsForProvider(providerId)
        _fetchingProviderIds.update { it - providerId }
        _uiFeedback.value = res.fold(
            onSuccess = { count -> "$count models synced" },
            onFailure = { err -> err.message ?: "Failed to fetch models" }
        )
    }

    // Model Explorer
    fun updateModel(model: AiModelEntity) = viewModelScope.launch { repo.updateModel(model) }
    fun setDefaultModel(modelId: Long) = viewModelScope.launch {
        repo.setDefaultModel(modelId)
        _selectedChatModelId.value = modelId
    }
    fun deleteModel(modelId: Long) = viewModelScope.launch { repo.deleteModel(modelId) }
    fun addManualModel(
        providerId: Long,
        modelId: String,
        alias: String,
        caps: Set<ModelCapability>
    ) = viewModelScope.launch {
        repo.addManualModel(providerId, modelId, alias, caps)
    }

    // Chat
    fun selectChatModel(modelId: Long) {
        _selectedChatModelId.value = modelId
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val conv = conversations.value.firstOrNull { it.id == convId } ?: return@launch
            repo.updateConversation(conv.copy(selectedModelEntityId = modelId))
        }
    }

    fun selectConversation(conversationId: Long?) {
        stopChatGeneration()
        _activeConversationId.value = conversationId
        val conv = conversations.value.firstOrNull { it.id == conversationId }
        if (conv?.selectedModelEntityId != null) {
            _selectedChatModelId.value = conv.selectedModelEntityId
        }
    }

    fun startNewChat() {
        stopChatGeneration()
        _activeConversationId.value = null
        _pendingChatImageUri.value = null
    }

    fun setPendingChatImage(uri: String?) {
        _pendingChatImageUri.value = uri
    }

    fun createFolder(name: String, colorHex: String = "#9181FF") = viewModelScope.launch {
        if (name.isNotBlank()) repo.createFolder(name, colorHex)
    }

    fun deleteFolder(folderId: Long) = viewModelScope.launch { repo.deleteFolder(folderId) }

    fun renameConversation(conv: ConversationEntity, newTitle: String) = viewModelScope.launch {
        if (newTitle.isNotBlank()) repo.updateConversation(conv.copy(title = newTitle.trim()))
    }

    fun toggleArchiveConversation(conv: ConversationEntity) = viewModelScope.launch {
        repo.updateConversation(conv.copy(isArchived = !conv.isArchived))
    }

    fun moveConversationToFolder(conv: ConversationEntity, folderId: Long?) = viewModelScope.launch {
        repo.updateConversation(conv.copy(folderId = folderId))
    }

    fun deleteConversation(convId: Long) = viewModelScope.launch {
        if (_activeConversationId.value == convId) _activeConversationId.value = null
        repo.deleteConversation(convId)
    }

    fun stopChatGeneration() {
        chatStreamJob?.cancel()
        chatStreamJob = null
        if (_isChatStreaming.value) {
            val partial = _streamingContent.value
            val convId = _activeConversationId.value
            val model = enabledModels.value.firstOrNull { it.id == _selectedChatModelId.value }
            _isChatStreaming.value = false
            _streamingContent.value = ""
            if (convId != null && partial.isNotBlank()) {
                viewModelScope.launch {
                    repo.insertMessage(
                        ChatMessageEntity(
                            conversationId = convId,
                            role = "assistant",
                            content = partial,
                            modelName = model?.effectiveName().orEmpty()
                        )
                    )
                }
            }
        }
    }

    fun sendChatMessage(text: String, rateLimitMessage: String) {
        val trimmed = text.trim()
        val imageUri = _pendingChatImageUri.value
        if (trimmed.isEmpty() && imageUri == null) return
        val model = enabledModels.value.firstOrNull { it.id == _selectedChatModelId.value }
        if (model == null) {
            _uiFeedback.value = "No active model selected"
            return
        }

        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _uiFeedback.value = rateLimitMessage
                return@launch
            }
            val convId = _activeConversationId.value ?: repo.createConversation(
                title = trimmed.take(42).ifBlank { "Image Chat" },
                modelId = model.id
            ).also { _activeConversationId.value = it }

            _pendingChatImageUri.value = null
            repo.insertMessage(
                ChatMessageEntity(
                    conversationId = convId,
                    role = "user",
                    content = trimmed,
                    attachmentUri = imageUri
                )
            )
            conversations.value.firstOrNull { it.id == convId }?.let {
                repo.updateConversation(it)
            }
            launchChatStream(convId, model)
        }
    }

    fun editAndResendUserMessage(message: ChatMessageEntity, newContent: String, rateLimitMessage: String) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        val model = enabledModels.value.firstOrNull { it.id == _selectedChatModelId.value } ?: return
        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _uiFeedback.value = rateLimitMessage
                return@launch
            }
            repo.deleteMessagesFrom(message.conversationId, message.id)
            repo.insertMessage(
                ChatMessageEntity(
                    conversationId = message.conversationId,
                    role = "user",
                    content = trimmed,
                    attachmentUri = message.attachmentUri
                )
            )
            launchChatStream(message.conversationId, model)
        }
    }

    fun continueIncompleteResponse(assistantMessage: ChatMessageEntity, rateLimitMessage: String) {
        val model = enabledModels.value.firstOrNull { it.id == _selectedChatModelId.value } ?: return
        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _uiFeedback.value = rateLimitMessage
                return@launch
            }
            val history = repo.getMessagesOnce(assistantMessage.conversationId)
            val turns = buildTurns(history) + ChatTurn(
                role = "user",
                text = "Continue seamlessly from exactly where you stopped without repeating previous text."
            )
            streamIntoExistingOrNewAssistantMessage(
                conversationId = assistantMessage.conversationId,
                model = model,
                turns = turns,
                existingAssistantMsg = assistantMessage
            )
        }
    }

    private suspend fun launchChatStream(conversationId: Long, model: AiModelEntity) {
        val history = repo.getMessagesOnce(conversationId)
        val turns = buildTurns(history)
        streamIntoExistingOrNewAssistantMessage(
            conversationId = conversationId,
            model = model,
            turns = turns,
            existingAssistantMsg = null
        )
    }

    private suspend fun streamIntoExistingOrNewAssistantMessage(
        conversationId: Long,
        model: AiModelEntity,
        turns: List<ChatTurn>,
        existingAssistantMsg: ChatMessageEntity?
    ) {
        chatStreamJob?.cancel()
        val flow = repo.streamModelCompletion(model, turns, featureType = "CHAT") ?: run {
            _uiFeedback.value = "Provider disabled or missing"
            return
        }

        val basePrefix = existingAssistantMsg?.content.orEmpty()
        _isChatStreaming.value = true
        _streamingContent.value = basePrefix

        chatStreamJob = viewModelScope.launch {
            flow.collect { event ->
                when (event) {
                    is StreamEvent.Delta -> {
                        _streamingContent.value += event.text
                    }
                    is StreamEvent.Completed -> {
                        val finalContent = if (basePrefix.isNotEmpty()) {
                            "$basePrefix${event.fullText}"
                        } else {
                            event.fullText
                        }
                        val cost = repo.calculateEstimatedCost(model, event.inputTokens, event.outputTokens)
                        if (existingAssistantMsg != null) {
                            repo.updateMessage(
                                existingAssistantMsg.copy(
                                    content = finalContent,
                                    latencyMs = event.latencyMs,
                                    inputTokens = event.inputTokens,
                                    outputTokens = event.outputTokens,
                                    estimatedCostUsd = cost
                                )
                            )
                        } else {
                            repo.insertMessage(
                                ChatMessageEntity(
                                    conversationId = conversationId,
                                    role = "assistant",
                                    content = finalContent,
                                    modelName = model.effectiveName(),
                                    latencyMs = event.latencyMs,
                                    inputTokens = event.inputTokens,
                                    outputTokens = event.outputTokens,
                                    estimatedCostUsd = cost
                                )
                            )
                        }
                        repo.recordUsage(
                            model = model,
                            featureType = "CHAT",
                            inputTokens = event.inputTokens,
                            outputTokens = event.outputTokens,
                            latencyMs = event.latencyMs,
                            isSuccess = true,
                            errorMessage = null
                        )
                        _isChatStreaming.value = false
                        _streamingContent.value = ""
                    }
                    is StreamEvent.Failed -> {
                        if (existingAssistantMsg == null) {
                            repo.insertMessage(
                                ChatMessageEntity(
                                    conversationId = conversationId,
                                    role = "assistant",
                                    content = event.errorMessage,
                                    modelName = model.effectiveName(),
                                    latencyMs = event.latencyMs,
                                    isError = true
                                )
                            )
                        } else {
                            _uiFeedback.value = event.errorMessage
                        }
                        repo.recordUsage(
                            model = model,
                            featureType = "CHAT",
                            inputTokens = null,
                            outputTokens = null,
                            latencyMs = event.latencyMs,
                            isSuccess = false,
                            errorMessage = event.errorMessage
                        )
                        _isChatStreaming.value = false
                        _streamingContent.value = ""
                    }
                }
            }
        }
    }

    private suspend fun buildTurns(messages: List<ChatMessageEntity>): List<ChatTurn> {
        return messages.filter { !it.isError && (it.role == "user" || it.role == "assistant") }
            .map { msg ->
                val encoded = msg.attachmentUri?.let { encodeImageUriToBase64(Uri.parse(it)) }
                ChatTurn(
                    role = msg.role,
                    text = msg.content,
                    imageBase64 = encoded?.first,
                    imageMimeType = encoded?.second
                )
            }
    }

    private suspend fun encodeImageUriToBase64(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val cr = getApplication<Application>().contentResolver
            val mime = cr.getType(uri) ?: "image/jpeg"
            cr.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return@withContext null
                val maxDim = 1280
                val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else {
                    bmp
                }
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP) to mime
            }
        }.getOrNull()
    }

    // Arena
    fun toggleArenaModel(modelId: Long) {
        _arenaSelectedModelIds.update { current ->
            if (modelId in current) current - modelId
            else if (current.size < 4) current + modelId
            else current
        }
    }

    fun runArenaPrompt(prompt: String, rateLimitMessage: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        val selected = enabledModels.value.filter { it.id in _arenaSelectedModelIds.value }
        if (selected.isEmpty()) return

        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _uiFeedback.value = rateLimitMessage
                return@launch
            }
            arenaJobs.forEach { it.cancel() }
            arenaJobs.clear()

            val provMap = providers.value.associateBy { it.id }
            _arenaColumns.value = selected.map { model ->
                ArenaColumnState(
                    model = model,
                    providerName = provMap[model.providerId]?.name ?: model.vendor,
                    isStreaming = true
                )
            }

            selected.forEach { model ->
                val job = launch {
                    val flow = repo.streamModelCompletion(
                        model = model,
                        turns = listOf(ChatTurn(role = "user", text = trimmed)),
                        featureType = "ARENA"
                    )
                    if (flow == null) {
                        updateArenaColumn(model.id) {
                            it.copy(isStreaming = false, errorMessage = "Provider disabled")
                        }
                        return@launch
                    }
                    flow.collect { event ->
                        when (event) {
                            is StreamEvent.Delta -> {
                                updateArenaColumn(model.id) { it.copy(output = it.output + event.text) }
                            }
                            is StreamEvent.Completed -> {
                                updateArenaColumn(model.id) {
                                    it.copy(
                                        output = event.fullText,
                                        isStreaming = false,
                                        latencyMs = event.latencyMs,
                                        inputTokens = event.inputTokens,
                                        outputTokens = event.outputTokens
                                    )
                                }
                                repo.recordUsage(
                                    model = model,
                                    featureType = "ARENA",
                                    inputTokens = event.inputTokens,
                                    outputTokens = event.outputTokens,
                                    latencyMs = event.latencyMs,
                                    isSuccess = true,
                                    errorMessage = null
                                )
                            }
                            is StreamEvent.Failed -> {
                                updateArenaColumn(model.id) {
                                    it.copy(
                                        isStreaming = false,
                                        latencyMs = event.latencyMs,
                                        errorMessage = event.errorMessage
                                    )
                                }
                                repo.recordUsage(
                                    model = model,
                                    featureType = "ARENA",
                                    inputTokens = null,
                                    outputTokens = null,
                                    latencyMs = event.latencyMs,
                                    isSuccess = false,
                                    errorMessage = event.errorMessage
                                )
                            }
                        }
                    }
                }
                arenaJobs.add(job)
            }
        }
    }

    fun markArenaBest(modelId: Long) {
        _arenaColumns.update { cols -> cols.map { it.copy(isBest = it.model.id == modelId) } }
    }

    fun critiqueArenaResponse(targetModelId: Long, criticModel: AiModelEntity, rateLimitMessage: String) {
        val targetCol = _arenaColumns.value.firstOrNull { it.model.id == targetModelId } ?: return
        if (targetCol.output.isBlank()) return
        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _uiFeedback.value = rateLimitMessage
                return@launch
            }
            updateArenaColumn(targetModelId) { it.copy(isCritiquing = true, critiqueOutput = "") }
            val prompt = "Review and critically evaluate the following AI response generated by ${targetCol.model.effectiveName()}. Highlight strengths, factual/logical gaps, and improvements:\n\n${targetCol.output}"
            val flow = repo.streamModelCompletion(
                model = criticModel,
                turns = listOf(ChatTurn(role = "user", text = prompt)),
                featureType = "ARENA_CRITIQUE"
            )
            if (flow == null) {
                updateArenaColumn(targetModelId) { it.copy(isCritiquing = false, critiqueOutput = "Provider disabled") }
                return@launch
            }
            flow.collect { ev ->
                when (ev) {
                    is StreamEvent.Delta -> updateArenaColumn(targetModelId) {
                        it.copy(critiqueOutput = (it.critiqueOutput.orEmpty()) + ev.text)
                    }
                    is StreamEvent.Completed -> {
                        updateArenaColumn(targetModelId) {
                            it.copy(isCritiquing = false, critiqueOutput = ev.fullText)
                        }
                        repo.recordUsage(
                            model = criticModel,
                            featureType = "ARENA_CRITIQUE",
                            inputTokens = ev.inputTokens,
                            outputTokens = ev.outputTokens,
                            latencyMs = ev.latencyMs,
                            isSuccess = true,
                            errorMessage = null
                        )
                    }
                    is StreamEvent.Failed -> updateArenaColumn(targetModelId) {
                        it.copy(isCritiquing = false, critiqueOutput = "Error: ${ev.errorMessage}")
                    }
                }
            }
        }
    }

    private fun updateArenaColumn(modelId: Long, transform: (ArenaColumnState) -> ArenaColumnState) {
        _arenaColumns.update { list -> list.map { if (it.model.id == modelId) transform(it) else it } }
    }

    // Toolbox
    fun selectTool(tool: ToolboxAction) {
        stopAudioPlayback()
        _toolboxState.update {
            it.copy(
                selectedTool = tool,
                outputText = "",
                generatedImageBytes = null,
                generatedImageUrl = null,
                generatedAudioFile = null,
                errorMessage = null
            )
        }
    }

    fun updateToolboxInput(text: String) = _toolboxState.update { it.copy(inputText = text) }
    fun updateToolboxLanguage(lang: String) = _toolboxState.update { it.copy(targetLanguage = lang) }
    fun updateToolboxTone(tone: String) = _toolboxState.update { it.copy(toneStyle = tone) }
    fun setToolboxImageUri(uri: String?) = _toolboxState.update { it.copy(attachedImageUri = uri) }

    fun attachTextFile(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        val cr = getApplication<Application>().contentResolver
        val name = queryDisplayName(uri) ?: "document.txt"
        val content = runCatching {
            cr.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(24000) }
        }.getOrNull()
        _toolboxState.update {
            it.copy(
                attachedFileName = name,
                attachedFileContent = content,
                errorMessage = if (content == null) "Could not read file text" else null
            )
        }
    }

    fun attachAudioFile(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        val cr = getApplication<Application>().contentResolver
        val name = queryDisplayName(uri) ?: "audio.mp3"
        val outFile = File(getApplication<Application>().cacheDir, "input_${System.currentTimeMillis()}_$name")
        val ok = runCatching {
            cr.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            true
        }.getOrDefault(false)
        _toolboxState.update {
            it.copy(
                attachedFileName = name,
                attachedAudioFile = if (ok) outFile else null,
                errorMessage = if (!ok) "Could not read audio file" else null
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val cr = getApplication<Application>().contentResolver
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return uri.lastPathSegment
    }

    fun runToolbox(model: AiModelEntity, rateLimitMessage: String) {
        val state = _toolboxState.value
        toolboxStreamJob?.cancel()
        stopAudioPlayback()

        viewModelScope.launch {
            if (!repo.checkRateLimit()) {
                _toolboxState.update { it.copy(errorMessage = rateLimitMessage) }
                return@launch
            }
            _toolboxState.update {
                it.copy(
                    isRunning = true,
                    outputText = "",
                    generatedImageBytes = null,
                    generatedImageUrl = null,
                    generatedAudioFile = null,
                    errorMessage = null
                )
            }

            when (state.selectedTool) {
                ToolboxAction.IMAGE_GEN -> {
                    val res = repo.generateImageWithModel(model, state.inputText)
                    _toolboxState.update {
                        it.copy(
                            isRunning = false,
                            generatedImageBytes = res.bytes,
                            generatedImageUrl = res.imageUrl,
                            outputText = res.revisedPrompt.orEmpty(),
                            errorMessage = res.error
                        )
                    }
                }
                ToolboxAction.TEXT_TO_SPEECH -> {
                    val res = repo.generateSpeechWithModel(model, state.inputText)
                    _toolboxState.update {
                        it.copy(
                            isRunning = false,
                            generatedAudioFile = res.file,
                            errorMessage = res.error
                        )
                    }
                }
                ToolboxAction.SPEECH_TO_TEXT -> {
                    val audio = state.attachedAudioFile
                    if (audio == null) {
                        _toolboxState.update { it.copy(isRunning = false, errorMessage = "Select an audio file first") }
                        return@launch
                    }
                    val res = repo.transcribeAudioWithModel(model, audio)
                    _toolboxState.update {
                        it.copy(
                            isRunning = false,
                            outputText = res.text.orEmpty(),
                            errorMessage = res.error
                        )
                    }
                }
                ToolboxAction.VIDEO_PROCESS -> {
                    _toolboxState.update {
                        it.copy(isRunning = false, errorMessage = "Video API is not available on this model")
                    }
                }
                else -> {
                    val prompt = buildToolboxPrompt(state)
                    val encodedImage = if (state.selectedTool == ToolboxAction.IMAGE_ANALYZE && state.attachedImageUri != null) {
                        encodeImageUriToBase64(Uri.parse(state.attachedImageUri))
                    } else null

                    val flow = repo.streamModelCompletion(
                        model = model,
                        turns = listOf(
                            ChatTurn(
                                role = "user",
                                text = prompt,
                                imageBase64 = encodedImage?.first,
                                imageMimeType = encodedImage?.second
                            )
                        ),
                        featureType = "TOOLBOX_${state.selectedTool.name}"
                    )
                    if (flow == null) {
                        _toolboxState.update { it.copy(isRunning = false, errorMessage = "Provider disabled") }
                        return@launch
                    }
                    toolboxStreamJob = launch {
                        flow.collect { ev ->
                            when (ev) {
                                is StreamEvent.Delta -> _toolboxState.update { it.copy(outputText = it.outputText + ev.text) }
                                is StreamEvent.Completed -> {
                                    _toolboxState.update { it.copy(isRunning = false, outputText = ev.fullText) }
                                    repo.recordUsage(
                                        model = model,
                                        featureType = "TOOLBOX_${state.selectedTool.name}",
                                        inputTokens = ev.inputTokens,
                                        outputTokens = ev.outputTokens,
                                        latencyMs = ev.latencyMs,
                                        isSuccess = true,
                                        errorMessage = null
                                    )
                                }
                                is StreamEvent.Failed -> {
                                    _toolboxState.update { it.copy(isRunning = false, errorMessage = ev.errorMessage) }
                                    repo.recordUsage(
                                        model = model,
                                        featureType = "TOOLBOX_${state.selectedTool.name}",
                                        inputTokens = null,
                                        outputTokens = null,
                                        latencyMs = ev.latencyMs,
                                        isSuccess = false,
                                        errorMessage = ev.errorMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun buildToolboxPrompt(state: ToolboxUiState): String {
        val input = state.inputText.trim()
        val fileBlock = if (!state.attachedFileContent.isNullOrBlank()) {
            "\n\n[File: ${state.attachedFileName}]\n${state.attachedFileContent}"
        } else ""
        return when (state.selectedTool) {
            ToolboxAction.GENERATE_TEXT -> input
            ToolboxAction.SUMMARIZE -> "Summarize the following text clearly with key takeaways:\n\n$input"
            ToolboxAction.TRANSLATE -> "Translate the following text accurately and naturally into ${state.targetLanguage}:\n\n$input"
            ToolboxAction.PROOFREAD -> "Proofread, fix grammar, spelling, and clarity while preserving the original meaning and language:\n\n$input"
            ToolboxAction.BRAINSTORM -> "Generate creative, actionable ideas and structured angles for the following topic:\n\n$input"
            ToolboxAction.REWRITE_TONE -> "Rewrite the following text using a ${state.toneStyle} tone:\n\n$input"
            ToolboxAction.PROMPT_ENGINEER -> "Design an expert-level, structured AI prompt for this objective (include role, constraints, steps, and output format):\n\n$input"
            ToolboxAction.CODE_ASSISTANT -> "Write clean, production-quality code and brief explanation for:\n\n$input"
            ToolboxAction.CODE_EXPLAIN -> "Explain how the following code works step-by-step, highlighting architecture and edge cases:\n\n$input"
            ToolboxAction.CODE_DEBUG -> "Find bugs, security issues, and logic flaws in the following code and provide the fixed version:\n\n$input"
            ToolboxAction.FILE_ANALYZE -> "Analyze the attached file thoroughly (structure, insights, issues, summary). User instructions: $input$fileBlock"
            ToolboxAction.FILE_EXTRACT -> "Extract structured key facts, entities, dates, metrics, and JSON/table summary from the attached file. User instructions: $input$fileBlock"
            ToolboxAction.IMAGE_ANALYZE -> input.ifBlank { "Describe and analyze this image in detail." }
            else -> input
        }
    }

    fun toggleAudioPlayback() {
        val file = _toolboxState.value.generatedAudioFile ?: return
        if (_toolboxState.value.isPlayingAudio) {
            stopAudioPlayback()
            return
        }
        runCatching {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    _toolboxState.update { it.copy(isPlayingAudio = false) }
                }
                start()
            }
            _toolboxState.update { it.copy(isPlayingAudio = true) }
        }.onFailure { err ->
            _toolboxState.update { it.copy(isPlayingAudio = false, errorMessage = err.localizedMessage) }
        }
    }

    fun stopAudioPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _toolboxState.update { it.copy(isPlayingAudio = false) }
    }

    // Prompts
    fun savePrompt(existing: PromptTemplateEntity?, title: String, category: String, content: String, isFav: Boolean) =
        viewModelScope.launch {
            if (existing == null) {
                repo.savePrompt(
                    PromptTemplateEntity(
                        title = title.trim(),
                        category = category.trim().ifBlank { "General" },
                        content = content,
                        isFavorite = isFav
                    )
                )
            } else {
                repo.updatePrompt(
                    existing.copy(
                        title = title.trim(),
                        category = category.trim().ifBlank { "General" },
                        content = content,
                        isFavorite = isFav
                    )
                )
            }
        }

    fun toggleFavoritePrompt(prompt: PromptTemplateEntity) = viewModelScope.launch {
        repo.updatePrompt(prompt.copy(isFavorite = !prompt.isFavorite))
    }

    fun deletePrompt(promptId: Long) = viewModelScope.launch { repo.deletePrompt(promptId) }

    fun openPromptInNewChat(promptText: String, rateLimitMessage: String) {
        startNewChat()
        sendChatMessage(promptText, rateLimitMessage)
    }

    fun openTextInNewChat(initialAssistantText: String) {
        viewModelScope.launch {
            val convId = repo.createConversation(
                title = initialAssistantText.take(36).ifBlank { "Toolbox Output" },
                modelId = _selectedChatModelId.value
            )
            repo.insertMessage(
                ChatMessageEntity(
                    conversationId = convId,
                    role = "assistant",
                    content = initialAssistantText,
                    modelName = enabledModels.value.firstOrNull { it.id == _selectedChatModelId.value }?.effectiveName().orEmpty()
                )
            )
            _activeConversationId.value = convId
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAudioPlayback()
    }
}
