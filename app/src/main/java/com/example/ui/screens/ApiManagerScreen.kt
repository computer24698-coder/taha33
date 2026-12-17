package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.AuthType
import com.example.data.local.ConnectionStatus
import com.example.data.local.ProviderFormat
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NovaCard
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.JetBrainsMonoFontFamily

private data class ProviderPreset(
    val label: String,
    val format: ProviderFormat,
    val baseUrl: String,
    val authType: AuthType,
    val suggestedModels: String
)

private val PRESETS = listOf(
    ProviderPreset("OpenAI", ProviderFormat.OPENAI_COMPATIBLE, "https://api.openai.com/v1", AuthType.BEARER, "gpt-4o, gpt-4o-mini"),
    ProviderPreset("Google Gemini", ProviderFormat.GOOGLE_GEMINI, "https://generativelanguage.googleapis.com/v1beta", AuthType.X_GOOG_API_KEY, "gemini-2.5-flash, gemini-2.5-pro"),
    ProviderPreset("Anthropic", ProviderFormat.ANTHROPIC, "https://api.anthropic.com/v1", AuthType.X_API_KEY, "claude-sonnet-4-20250514"),
    ProviderPreset("OpenRouter", ProviderFormat.OPENAI_COMPATIBLE, "https://openrouter.ai/api/v1", AuthType.BEARER, ""),
    ProviderPreset("Groq", ProviderFormat.OPENAI_COMPATIBLE, "https://api.groq.com/openai/v1", AuthType.BEARER, ""),
    ProviderPreset("DeepSeek", ProviderFormat.OPENAI_COMPATIBLE, "https://api.deepseek.com/v1", AuthType.BEARER, "deepseek-chat, deepseek-reasoner"),
    ProviderPreset("Custom REST", ProviderFormat.CUSTOM_REST, "https://", AuthType.BEARER, "")
)

@Composable
fun ApiManagerScreen(
    providers: List<ApiProviderEntity>,
    allModels: List<AiModelEntity>,
    testingIds: Set<Long>,
    fetchingIds: Set<Long>,
    onSaveProvider: (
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
    ) -> Unit,
    onRemoveKey: (Long) -> Unit,
    onToggleEnabled: (ApiProviderEntity) -> Unit,
    onDeleteProvider: (Long) -> Unit,
    onTestConnection: (Long) -> Unit,
    onFetchModels: (Long) -> Unit
) {
    val strings = LocalStrings.current
    var editingProvider by remember { mutableStateOf<ApiProviderEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProvider = null
                    showSheet = true
                },
                modifier = Modifier.testTag("add_api_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addNewApi)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.apiManagerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (providers.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Api,
                        title = strings.addNewApi,
                        subtitle = strings.onboardingSubtitle,
                        actionLabel = strings.addApi,
                        onAction = {
                            editingProvider = null
                            showSheet = true
                        }
                    )
                }
            } else {
                items(providers, key = { it.id }) { provider ->
                    val status = runCatching { ConnectionStatus.valueOf(provider.status) }
                        .getOrDefault(ConnectionStatus.UNTESTED)
                    val modelCount = allModels.count { it.providerId == provider.id }
                    val isTesting = provider.id in testingIds
                    val isFetching = provider.id in fetchingIds

                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${provider.format} • $modelCount ${strings.modelsCountSuffix}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = provider.isEnabled,
                                onCheckedChange = { onToggleEnabled(provider) }
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = provider.baseUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (provider.hasStoredKey) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Key: ${provider.maskedKeyPreview}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        StatusPill(status = status, latencyMs = provider.lastLatencyMs)

                        if (!provider.lastErrorMessage.isNullOrBlank() && status == ConnectionStatus.ERROR) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = provider.lastErrorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onTestConnection(provider.id) },
                                enabled = !isTesting,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isTesting) strings.testing else strings.testConnection,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { onFetchModels(provider.id) },
                                enabled = !isFetching,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isFetching) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isFetching) strings.fetchingModels else strings.fetchModels,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (provider.hasStoredKey) {
                                IconButton(onClick = { onRemoveKey(provider.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyOff,
                                        contentDescription = strings.removeStoredKey
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingProvider = provider
                                    showSheet = true
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = strings.edit)
                            }
                            IconButton(onClick = { confirmDeleteId = provider.id }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        ApiProviderEditorSheet(
            existing = editingProvider,
            onDismiss = { showSheet = false },
            onSave = { name, format, baseUrl, endpointPath, authType, customHeader, apiKey, keepKey, headersJson, paramsJson, manualModels, enabled ->
                onSaveProvider(
                    editingProvider?.id,
                    name,
                    format,
                    baseUrl,
                    endpointPath,
                    authType,
                    customHeader,
                    apiKey,
                    keepKey,
                    headersJson,
                    paramsJson,
                    manualModels,
                    enabled
                ) {
                    showSheet = false
                }
            }
        )
    }

    confirmDeleteId?.let { idToDelete ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text(strings.delete) },
            text = { Text(strings.deleteAllApiKeysDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProvider(idToDelete)
                        confirmDeleteId = null
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteId = null }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ApiProviderEditorSheet(
    existing: ApiProviderEntity?,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var format by remember {
        mutableStateOf(
            existing?.format?.let { runCatching { ProviderFormat.valueOf(it) }.getOrNull() }
                ?: ProviderFormat.OPENAI_COMPATIBLE
        )
    }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: "https://api.openai.com/v1") }
    var endpointPath by remember { mutableStateOf(existing?.endpointPath.orEmpty()) }
    var authType by remember {
        mutableStateOf(
            existing?.authType?.let { runCatching { AuthType.valueOf(it) }.getOrNull() }
                ?: AuthType.BEARER
        )
    }
    var customAuthHeader by remember { mutableStateOf(existing?.customAuthHeaderName.orEmpty()) }
    var apiKey by remember { mutableStateOf("") }
    var keepExistingKey by remember { mutableStateOf(existing?.hasStoredKey == true) }
    var showKey by remember { mutableStateOf(false) }
    var customHeaders by remember { mutableStateOf(existing?.customHeadersJson ?: "{}") }
    var customParams by remember { mutableStateOf(existing?.customParamsJson ?: "{}") }
    var manualModels by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) strings.addNewApi else strings.editApi,
                style = MaterialTheme.typography.titleLarge
            )

            if (existing == null) {
                Text(strings.providerPresets, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PRESETS.forEach { preset ->
                        FilterChip(
                            selected = name == preset.label && baseUrl == preset.baseUrl,
                            onClick = {
                                name = preset.label
                                format = preset.format
                                baseUrl = preset.baseUrl
                                authType = preset.authType
                                if (manualModels.isBlank()) manualModels = preset.suggestedModels
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.providerName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("api_name_input")
            )

            Text(strings.apiFormat, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProviderFormat.entries.forEach { item ->
                    FilterChip(
                        selected = format == item,
                        onClick = {
                            format = item
                            if (existing == null) {
                                authType = when (item) {
                                    ProviderFormat.GOOGLE_GEMINI -> AuthType.X_GOOG_API_KEY
                                    ProviderFormat.ANTHROPIC -> AuthType.X_API_KEY
                                    else -> AuthType.BEARER
                                }
                            }
                        },
                        label = { Text(item.name) }
                    )
                }
            }

            Text(strings.authType, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AuthType.entries.forEach { item ->
                    FilterChip(
                        selected = authType == item,
                        onClick = { authType = item },
                        label = { Text(item.name) }
                    )
                }
            }

            if (authType == AuthType.CUSTOM_HEADER || authType == AuthType.QUERY_PARAM) {
                OutlinedTextField(
                    value = customAuthHeader,
                    onValueChange = { customAuthHeader = it },
                    label = { Text(strings.customAuthHeader) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (authType != AuthType.NONE) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        if (it.isNotBlank()) keepExistingKey = false
                    },
                    label = { Text(strings.apiKey) },
                    placeholder = {
                        Text(
                            if (keepExistingKey && existing != null) existing.maskedKeyPreview
                            else strings.apiKeyHint
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = strings.apiKey
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("api_key_input")
                )
            }

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text(strings.baseUrl) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("api_baseurl_input")
            )

            OutlinedTextField(
                value = endpointPath,
                onValueChange = { endpointPath = it },
                label = { Text(strings.endpointPath) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = manualModels,
                onValueChange = { manualModels = it },
                label = { Text(strings.manualModels) },
                placeholder = { Text(strings.manualModelsHint) },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = customHeaders,
                onValueChange = { customHeaders = it },
                label = { Text(strings.customHeaders) },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = customParams,
                onValueChange = { customParams = it },
                label = { Text(strings.customParams) },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text(strings.cancel) }

                Button(
                    onClick = {
                        onSave(
                            name.ifBlank { format.name },
                            format,
                            baseUrl,
                            endpointPath,
                            authType.name,
                            customAuthHeader,
                            apiKey.ifBlank { null },
                            keepExistingKey,
                            customHeaders,
                            customParams,
                            manualModels,
                            existing?.isEnabled ?: true
                        )
                    },
                    enabled = baseUrl.isNotBlank(),
                    modifier = Modifier.weight(1f).testTag("save_api_button")
                ) { Text(strings.save) }
            }
        }
    }
}
