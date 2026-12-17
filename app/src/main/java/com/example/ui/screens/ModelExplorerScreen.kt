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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ModelCapability
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelExplorerScreen(
    providers: List<ApiProviderEntity>,
    allModels: List<AiModelEntity>,
    onUpdateModel: (AiModelEntity) -> Unit,
    onSetDefaultModel: (Long) -> Unit,
    onDeleteModel: (Long) -> Unit,
    onAddManualModel: (providerId: Long, modelId: String, alias: String, caps: Set<ModelCapability>) -> Unit,
    onNavigateToApiManager: () -> Unit
) {
    val strings = LocalStrings.current
    val providerMap = remember(providers) { providers.associateBy { it.id } }
    var search by remember { mutableStateOf("") }
    var selectedVendor by remember { mutableStateOf<String?>(null) }
    var editingModel by remember { mutableStateOf<AiModelEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val vendors = remember(allModels) { allModels.map { it.vendor }.distinct().sorted() }
    val filtered = remember(allModels, search, selectedVendor) {
        allModels.filter { model ->
            val vOk = selectedVendor == null || model.vendor == selectedVendor
            val sOk = search.isBlank() ||
                model.effectiveName().contains(search, ignoreCase = true) ||
                model.modelId.contains(search, ignoreCase = true)
            vOk && sOk
        }
    }

    Scaffold(
        floatingActionButton = {
            if (providers.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_manual_model_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.addManualModel)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.explorerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (allModels.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.AutoAwesome,
                        title = strings.noModelsAvailable,
                        subtitle = strings.onboardingSubtitle,
                        actionLabel = strings.connectFirstApi,
                        onAction = onNavigateToApiManager
                    )
                }
            } else {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(strings.search) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedVendor == null,
                                onClick = { selectedVendor = null },
                                label = { Text(strings.allVendors) }
                            )
                        }
                        items(vendors) { vendor ->
                            FilterChip(
                                selected = selectedVendor == vendor,
                                onClick = { selectedVendor = vendor },
                                label = { Text(vendor) }
                            )
                        }
                    }
                }

                items(filtered, key = { it.id }) { model ->
                    val provName = providerMap[model.providerId]?.name ?: model.vendor
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = model.effectiveName(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (model.isDefault) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = strings.defaultModelBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "$provName • ${model.vendor}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = model.modelId,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = model.isEnabled,
                                onCheckedChange = { onUpdateModel(model.copy(isEnabled = it)) }
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            model.capabilities().forEach { cap ->
                                AssistChip(
                                    onClick = {},
                                    label = { Text(cap.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = { onSetDefaultModel(model.id) }) {
                                Icon(
                                    imageVector = if (model.isDefault) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = strings.setAsDefault,
                                    tint = if (model.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingModel = model }) {
                                Icon(Icons.Rounded.Tune, contentDescription = strings.modelParameters)
                            }
                            IconButton(onClick = { onDeleteModel(model.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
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

    editingModel?.let { model ->
        ModelParametersSheet(
            model = model,
            onDismiss = { editingModel = null },
            onSave = { updated ->
                onUpdateModel(updated)
                editingModel = null
            }
        )
    }

    if (showAddDialog && providers.isNotEmpty()) {
        AddManualModelDialog(
            providers = providers,
            onDismiss = { showAddDialog = false },
            onAdd = { provId, modelId, alias, caps ->
                onAddManualModel(provId, modelId, alias, caps)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelParametersSheet(
    model: AiModelEntity,
    onDismiss: () -> Unit,
    onSave: (AiModelEntity) -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var alias by remember { mutableStateOf(model.alias) }
    var temp by remember { mutableFloatStateOf(model.temperature ?: 0.7f) }
    var topP by remember { mutableFloatStateOf(model.topP ?: 1.0f) }
    var maxTokensText by remember { mutableStateOf((model.maxOutputTokens ?: 2048).toString()) }
    var freqPenalty by remember { mutableFloatStateOf(model.frequencyPenalty ?: 0f) }
    var presPenalty by remember { mutableFloatStateOf(model.presencePenalty ?: 0f) }
    var systemPrompt by remember { mutableStateOf(model.systemPrompt) }
    var inPriceText by remember { mutableStateOf(model.inputPricePer1M?.toString().orEmpty()) }
    var outPriceText by remember { mutableStateOf(model.outputPricePer1M?.toString().orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.modelParameters, style = MaterialTheme.typography.titleLarge)
            Text(model.modelId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))

            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                label = { Text(strings.modelAlias) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("${strings.temperature}: ${((temp * 100).roundToInt() / 100.0)}")
            Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..2f)

            Text("${strings.topP}: ${((topP * 100).roundToInt() / 100.0)}")
            Slider(value = topP, onValueChange = { topP = it }, valueRange = 0.05f..1f)

            OutlinedTextField(
                value = maxTokensText,
                onValueChange = { maxTokensText = it.filter { ch -> ch.isDigit() } },
                label = { Text(strings.maxOutputTokens) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("${strings.frequencyPenalty}: ${((freqPenalty * 100).roundToInt() / 100.0)}")
            Slider(value = freqPenalty, onValueChange = { freqPenalty = it }, valueRange = -2f..2f)

            Text("${strings.presencePenalty}: ${((presPenalty * 100).roundToInt() / 100.0)}")
            Slider(value = presPenalty, onValueChange = { presPenalty = it }, valueRange = -2f..2f)

            OutlinedTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = { Text(strings.systemPrompt) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = inPriceText,
                    onValueChange = { inPriceText = it },
                    label = { Text(strings.inputPricePer1M) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = outPriceText,
                    onValueChange = { outPriceText = it },
                    label = { Text(strings.outputPricePer1M) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(strings.cancel) }
                Button(
                    onClick = {
                        onSave(
                            model.copy(
                                alias = alias.trim(),
                                temperature = temp,
                                topP = topP,
                                maxOutputTokens = maxTokensText.toIntOrNull(),
                                frequencyPenalty = if (freqPenalty == 0f) null else freqPenalty,
                                presencePenalty = if (presPenalty == 0f) null else presPenalty,
                                systemPrompt = systemPrompt,
                                inputPricePer1M = inPriceText.toDoubleOrNull(),
                                outputPricePer1M = outPriceText.toDoubleOrNull()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(strings.save) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddManualModelDialog(
    providers: List<ApiProviderEntity>,
    onDismiss: () -> Unit,
    onAdd: (Long, String, String, Set<ModelCapability>) -> Unit
) {
    val strings = LocalStrings.current
    var selectedProviderId by remember { mutableStateOf(providers.first().id) }
    var modelId by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var caps by remember { mutableStateOf(setOf(ModelCapability.CHAT, ModelCapability.STREAMING)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addManualModel) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    providers.forEach { prov ->
                        FilterChip(
                            selected = selectedProviderId == prov.id,
                            onClick = { selectedProviderId = prov.id },
                            label = { Text(prov.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text(strings.modelAlias) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.capabilitiesLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModelCapability.entries.forEach { cap ->
                        FilterChip(
                            selected = cap in caps,
                            onClick = {
                                caps = if (cap in caps) caps - cap else caps + cap
                            },
                            label = { Text(cap.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(selectedProviderId, modelId, alias, caps) },
                enabled = modelId.isNotBlank()
            ) { Text(strings.add) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
