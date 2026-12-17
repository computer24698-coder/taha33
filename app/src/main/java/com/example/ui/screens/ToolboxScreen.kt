package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ModelCapability
import com.example.data.preferences.AppLanguage
import com.example.ui.ToolboxAction
import com.example.ui.ToolboxUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MarkdownText
import com.example.ui.components.ModelSelectorDropdown
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolboxScreen(
    providers: List<ApiProviderEntity>,
    enabledModels: List<AiModelEntity>,
    selectedModelId: Long?,
    language: AppLanguage,
    state: ToolboxUiState,
    onSelectModel: (Long) -> Unit,
    onSelectTool: (ToolboxAction) -> Unit,
    onInputChanged: (String) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onToneChanged: (String) -> Unit,
    onAttachTextFile: (Uri) -> Unit,
    onAttachAudioFile: (Uri) -> Unit,
    onAttachImageUri: (String?) -> Unit,
    onRunTool: (AiModelEntity) -> Unit,
    onToggleAudioPlayback: () -> Unit,
    onOpenOutputInChat: (String) -> Unit,
    onNavigateToApiManager: () -> Unit
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var localModelId by remember(selectedModelId, enabledModels) {
        mutableStateOf(selectedModelId ?: enabledModels.firstOrNull()?.id)
    }

    val activeModel = enabledModels.firstOrNull { it.id == localModelId } ?: enabledModels.firstOrNull()
    val capableModelsForTool = remember(enabledModels, state.selectedTool) {
        enabledModels.filter { it.hasCapability(state.selectedTool.requiredCapability) }
    }
    val toolSupported = capableModelsForTool.isNotEmpty() ||
        (state.selectedTool.requiredCapability == ModelCapability.CHAT && enabledModels.isNotEmpty())
    val effectiveRunModel = if (activeModel != null && activeModel.hasCapability(state.selectedTool.requiredCapability)) {
        activeModel
    } else {
        capableModelsForTool.firstOrNull() ?: activeModel
    }

    val textFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAttachTextFile(uri)
    }
    val audioFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAttachAudioFile(uri)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAttachImageUri(uri.toString())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.toolboxSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (enabledModels.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Build,
                    title = strings.noModelsAvailable,
                    subtitle = strings.onboardingSubtitle,
                    actionLabel = strings.connectFirstApi,
                    onAction = onNavigateToApiManager
                )
            }
        } else {
            item {
                ModelSelectorDropdown(
                    models = enabledModels,
                    providers = providers,
                    selectedModelId = effectiveRunModel?.id,
                    onSelect = {
                        localModelId = it
                        onSelectModel(it)
                    }
                )
            }

            // Tool Groups
            item {
                NovaCard {
                    Text(strings.textTools, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolboxAction.entries.filter { it.isTextTool }.forEach { tool ->
                            FilterChip(
                                selected = state.selectedTool == tool,
                                onClick = { onSelectTool(tool) },
                                label = { Text(toolLabel(tool, language)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(strings.codeTools, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolboxAction.entries.filter { it.isCodeTool }.forEach { tool ->
                            FilterChip(
                                selected = state.selectedTool == tool,
                                onClick = { onSelectTool(tool) },
                                label = { Text(toolLabel(tool, language)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(strings.fileTools, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolboxAction.entries.filter { it.isFileTool }.forEach { tool ->
                            FilterChip(
                                selected = state.selectedTool == tool,
                                onClick = { onSelectTool(tool) },
                                label = { Text(toolLabel(tool, language)) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(strings.mediaTools, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolboxAction.entries.filter { it.isMediaTool }.forEach { tool ->
                            val supported = enabledModels.any { it.hasCapability(tool.requiredCapability) }
                            FilterChip(
                                selected = state.selectedTool == tool,
                                onClick = { onSelectTool(tool) },
                                enabled = supported,
                                label = { Text(toolLabel(tool, language)) }
                            )
                        }
                    }
                }
            }

            // Tool Execution Card
            item {
                NovaCard {
                    Text(
                        text = toolLabel(state.selectedTool, language),
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (!toolSupported) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = strings.unsupportedByConnectedApis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        if (state.selectedTool == ToolboxAction.TRANSLATE) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = state.targetLanguage,
                                onValueChange = onLanguageChanged,
                                label = { Text(strings.targetLanguage) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (state.selectedTool == ToolboxAction.REWRITE_TONE) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Professional", "Friendly", "Academic", "Concise", "Creative").forEach { tone ->
                                    FilterChip(
                                        selected = state.toneStyle == tone,
                                        onClick = { onToneChanged(tone) },
                                        label = { Text(tone) }
                                    )
                                }
                            }
                        }

                        if (state.selectedTool.isFileTool) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { textFilePicker.launch(arrayOf("text/*", "application/json", "*/*")) }
                            ) {
                                Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(state.attachedFileName ?: strings.pickFile)
                            }
                        }

                        if (state.selectedTool == ToolboxAction.IMAGE_ANALYZE) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.attachImage)
                            }
                            if (state.attachedImageUri != null) {
                                Spacer(Modifier.height(8.dp))
                                AsyncImage(
                                    model = state.attachedImageUri,
                                    contentDescription = strings.attachImage,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }

                        if (state.selectedTool == ToolboxAction.SPEECH_TO_TEXT) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { audioFilePicker.launch(arrayOf("audio/*")) }
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(state.attachedFileName ?: strings.pickAudioFile)
                            }
                        }

                        if (state.selectedTool != ToolboxAction.SPEECH_TO_TEXT) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = state.inputText,
                                onValueChange = onInputChanged,
                                label = { Text(strings.inputTextLabel) },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth().testTag("toolbox_input")
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { effectiveRunModel?.let(onRunTool) },
                            enabled = !state.isRunning && effectiveRunModel != null,
                            modifier = Modifier.fillMaxWidth().testTag("toolbox_run_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.run)
                        }
                    }

                    if (state.isRunning) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (!state.errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Output Section
            if (state.outputText.isNotBlank() || state.generatedImageBytes != null ||
                state.generatedImageUrl != null || state.generatedAudioFile != null
            ) {
                item {
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.outputResult, style = MaterialTheme.typography.titleMedium)
                            Row {
                                if (state.outputText.isNotBlank()) {
                                    IconButton(onClick = { clipboard.setText(AnnotatedString(state.outputText)) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy)
                                    }
                                    IconButton(onClick = { onOpenOutputInChat(state.outputText) }) {
                                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = strings.openInChat)
                                    }
                                }
                            }
                        }

                        state.generatedImageBytes?.let { bytes ->
                            val bmp = remember(bytes) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                            if (bmp != null) {
                                Spacer(Modifier.height(8.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = strings.outputResult,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }

                        state.generatedImageUrl?.let { url ->
                            Spacer(Modifier.height(8.dp))
                            AsyncImage(
                                model = url,
                                contentDescription = strings.outputResult,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }

                        state.generatedAudioFile?.let {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = onToggleAudioPlayback) {
                                Icon(
                                    imageVector = if (state.isPlayingAudio) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.isPlayingAudio) strings.stopAudio else strings.playAudio)
                            }
                        }

                        if (state.outputText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            MarkdownText(markdown = state.outputText)
                        }
                    }
                }
            }
        }
    }
}

private fun toolLabel(action: ToolboxAction, language: AppLanguage): String {
    val fa = language == AppLanguage.FA
    return when (action) {
        ToolboxAction.GENERATE_TEXT -> if (fa) "تولید متن" else "Text Generator"
        ToolboxAction.SUMMARIZE -> if (fa) "خلاصه‌سازی" else "Summarize"
        ToolboxAction.TRANSLATE -> if (fa) "ترجمه" else "Translate"
        ToolboxAction.PROOFREAD -> if (fa) "اصلاح نگارش" else "Proofread"
        ToolboxAction.BRAINSTORM -> if (fa) "تولید ایده" else "Brainstorm"
        ToolboxAction.REWRITE_TONE -> if (fa) "تغییر لحن" else "Rewrite Tone"
        ToolboxAction.PROMPT_ENGINEER -> if (fa) "ساخت پرامپت حرفه‌ای" else "Prompt Architect"
        ToolboxAction.CODE_ASSISTANT -> if (fa) "دستیار برنامه‌نویسی" else "Code Assistant"
        ToolboxAction.CODE_EXPLAIN -> if (fa) "توضیح کد" else "Explain Code"
        ToolboxAction.CODE_DEBUG -> if (fa) "اشکال‌زدایی کد" else "Debug Code"
        ToolboxAction.FILE_ANALYZE -> if (fa) "تحلیل فایل" else "Analyze File"
        ToolboxAction.FILE_EXTRACT -> if (fa) "استخراج اطلاعات فایل" else "Extract Info"
        ToolboxAction.IMAGE_GEN -> if (fa) "تولید تصویر" else "Image Gen"
        ToolboxAction.IMAGE_ANALYZE -> if (fa) "تحلیل تصویر" else "Vision Analysis"
        ToolboxAction.TEXT_TO_SPEECH -> if (fa) "تبدیل متن به صدا" else "Text to Speech"
        ToolboxAction.SPEECH_TO_TEXT -> if (fa) "تبدیل صدا به متن" else "Speech to Text"
        ToolboxAction.VIDEO_PROCESS -> if (fa) "ویدئو AI" else "Video AI"
    }
}
