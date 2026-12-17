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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PromptTemplateEntity
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptLibraryScreen(
    prompts: List<PromptTemplateEntity>,
    hasEnabledModel: Boolean,
    onSavePrompt: (existing: PromptTemplateEntity?, title: String, category: String, content: String, isFav: Boolean) -> Unit,
    onToggleFavorite: (PromptTemplateEntity) -> Unit,
    onDeletePrompt: (Long) -> Unit,
    onRunPromptInChat: (String) -> Unit
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }

    var editingPrompt by remember { mutableStateOf<PromptTemplateEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var runningPrompt by remember { mutableStateOf<PromptTemplateEntity?>(null) }

    val categories = remember(prompts) { prompts.map { it.category }.distinct().sorted() }
    val filtered = remember(prompts, search, selectedCategory, favoritesOnly) {
        prompts.filter { p ->
            val fOk = !favoritesOnly || p.isFavorite
            val cOk = selectedCategory == null || p.category == selectedCategory
            val qOk = search.isBlank() ||
                p.title.contains(search, ignoreCase = true) ||
                p.content.contains(search, ignoreCase = true)
            fOk && cOk && qOk
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingPrompt = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_prompt_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.newPrompt)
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
                    text = strings.promptLibrarySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text(strings.favoritesOnly) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(strings.allCategories) }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { prompt ->
                val vars = remember(prompt.content) { extractVariables(prompt.content) }
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prompt.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = prompt.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(prompt) }) {
                            Icon(
                                imageVector = if (prompt.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = strings.favoritesOnly,
                                tint = if (prompt.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = prompt.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (vars.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            vars.forEach { v ->
                                AssistChip(onClick = {}, label = { Text("{{$v}}", style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row {
                            IconButton(onClick = { clipboard.setText(AnnotatedString(prompt.content)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy)
                            }
                            IconButton(
                                onClick = {
                                    editingPrompt = prompt
                                    showEditor = true
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = strings.edit)
                            }
                            IconButton(onClick = { onDeletePrompt(prompt.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (vars.isEmpty()) {
                                    onRunPromptInChat(prompt.content)
                                } else {
                                    runningPrompt = prompt
                                }
                            },
                            enabled = hasEnabledModel
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.run)
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        PromptEditorDialog(
            existing = editingPrompt,
            onDismiss = { showEditor = false },
            onSave = { title, cat, content, fav ->
                onSavePrompt(editingPrompt, title, cat, content, fav)
                showEditor = false
            }
        )
    }

    runningPrompt?.let { prompt ->
        PromptVariablesDialog(
            prompt = prompt,
            onDismiss = { runningPrompt = null },
            onCopy = { resolved ->
                clipboard.setText(AnnotatedString(resolved))
                runningPrompt = null
            },
            onRun = { resolved ->
                onRunPromptInChat(resolved)
                runningPrompt = null
            }
        )
    }
}

@Composable
private fun PromptEditorDialog(
    existing: PromptTemplateEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: "General") }
    var content by remember { mutableStateOf(existing?.content.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.newPrompt else strings.editPrompt) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.promptTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(strings.promptCategory) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(strings.promptContent) },
                    supportingText = { Text(strings.promptVariablesHint) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, content, existing?.isFavorite ?: false) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun PromptVariablesDialog(
    prompt: PromptTemplateEntity,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onRun: (String) -> Unit
) {
    val strings = LocalStrings.current
    val vars = remember(prompt.content) { extractVariables(prompt.content) }
    val values = remember(prompt.id) { mutableStateMapOf<String, String>() }

    fun buildResolved(): String {
        var result = prompt.content
        vars.forEach { key ->
            result = result.replace("{{$key}}", values[key].orEmpty())
        }
        return result
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.fillVariablesTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                vars.forEach { v ->
                    OutlinedTextField(
                        value = values[v].orEmpty(),
                        onValueChange = { values[v] = it },
                        label = { Text(v) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onRun(buildResolved()) }) {
                Text(strings.runWithModel)
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(onClick = { onCopy(buildResolved()) }) {
                    Text(strings.copy)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
            }
        }
    )
}

private fun extractVariables(template: String): List<String> {
    return Regex("""\{\{([a-zA-Z0-9_\u0600-\u06FF]+)\}\}""")
        .findAll(template)
        .map { it.groupValues[1] }
        .distinct()
        .toList()
}
