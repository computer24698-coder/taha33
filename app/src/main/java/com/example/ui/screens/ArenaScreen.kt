package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.ui.ArenaColumnState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MarkdownText
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArenaScreen(
    providers: List<ApiProviderEntity>,
    enabledModels: List<AiModelEntity>,
    selectedModelIds: List<Long>,
    columns: List<ArenaColumnState>,
    onToggleModel: (Long) -> Unit,
    onSendToAll: (String) -> Unit,
    onMarkBest: (Long) -> Unit,
    onCritique: (targetModelId: Long, criticModel: AiModelEntity) -> Unit,
    onNavigateToApiManager: () -> Unit
) {
    val strings = LocalStrings.current
    val providerMap = remember(providers) { providers.associateBy { it.id } }
    var promptText by remember { mutableStateOf("") }
    var criticTargetModelId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.arenaSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (enabledModels.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CompareArrows,
                    title = strings.noModelsAvailable,
                    subtitle = strings.onboardingSubtitle,
                    actionLabel = strings.connectFirstApi,
                    onAction = onNavigateToApiManager
                )
            }
        } else {
            item {
                NovaCard {
                    Text(
                        text = strings.selectArenaModels,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        enabledModels.forEach { model ->
                            val prov = providerMap[model.providerId]?.name ?: model.vendor
                            FilterChip(
                                selected = model.id in selectedModelIds,
                                onClick = { onToggleModel(model.id) },
                                label = { Text("${model.effectiveName()} ($prov)") }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = { Text(strings.arenaPromptPlaceholder) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("arena_prompt_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onSendToAll(promptText) },
                        enabled = selectedModelIds.isNotEmpty() && promptText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("arena_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.sendToAll} (${selectedModelIds.size})")
                    }
                }
            }

            if (columns.isNotEmpty()) {
                item {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 700.dp
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                columns.forEach { col ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        ArenaColumnCard(
                                            col = col,
                                            onMarkBest = { onMarkBest(col.model.id) },
                                            onOpenCritique = { criticTargetModelId = col.model.id }
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                columns.forEach { col ->
                                    Box(modifier = Modifier.width(310.dp)) {
                                        ArenaColumnCard(
                                            col = col,
                                            onMarkBest = { onMarkBest(col.model.id) },
                                            onOpenCritique = { criticTargetModelId = col.model.id }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    criticTargetModelId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { criticTargetModelId = null },
            title = { Text(strings.pickCriticModel) },
            text = {
                Column {
                    enabledModels.forEach { critic ->
                        val prov = providerMap[critic.providerId]?.name ?: critic.vendor
                        TextButton(
                            onClick = {
                                onCritique(targetId, critic)
                                criticTargetModelId = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${critic.effectiveName()} ($prov)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { criticTargetModelId = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ArenaColumnCard(
    col: ArenaColumnState,
    onMarkBest: () -> Unit,
    onOpenCritique: () -> Unit
) {
    val strings = LocalStrings.current
    NovaCard(
        borderColor = if (col.isBest) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = col.model.effectiveName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = col.providerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (col.isBest) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.bestResponse,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        if (col.latencyMs != null || col.outputTokens != null) {
            Spacer(Modifier.height(6.dp))
            val stats = buildList {
                col.latencyMs?.let { add("${strings.latencyLabel}: ${it}ms") }
                col.outputTokens?.let { add("$it tok") }
            }.joinToString(" • ")
            Text(
                text = stats,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (col.isStreaming) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(10.dp))
        if (col.errorMessage != null) {
            Text(
                text = col.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        } else if (col.output.isNotEmpty()) {
            MarkdownText(markdown = col.output)
        }

        if (!col.isStreaming && col.output.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkBest,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.markAsBest, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onOpenCritique,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.critiqueWithModel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (col.isCritiquing || !col.critiqueOutput.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.critiqueResultTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            if (col.isCritiquing) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (!col.critiqueOutput.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                MarkdownText(markdown = col.critiqueOutput)
            }
        }
    }
}
