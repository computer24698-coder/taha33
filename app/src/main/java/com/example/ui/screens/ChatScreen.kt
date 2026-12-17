package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ChatFolderEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MarkdownText
import com.example.ui.components.ModelSelectorDropdown
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings

@Composable
fun ChatScreen(
    providers: List<ApiProviderEntity>,
    enabledModels: List<AiModelEntity>,
    selectedModelId: Long?,
    folders: List<ChatFolderEntity>,
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    messages: List<ChatMessageEntity>,
    isStreaming: Boolean,
    streamingContent: String,
    pendingImageUri: String?,
    onSelectModel: (Long) -> Unit,
    onSelectConversation: (Long?) -> Unit,
    onNewChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onAttachImage: (String?) -> Unit,
    onEditAndResend: (ChatMessageEntity, String) -> Unit,
    onContinueResponse: (ChatMessageEntity) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onRenameConversation: (ConversationEntity, String) -> Unit,
    onToggleArchiveConversation: (ConversationEntity) -> Unit,
    onMoveConversationToFolder: (ConversationEntity, Long?) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onNavigateToApiManager: () -> Unit
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var editBuffer by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingContent.length) {
        val target = messages.size + if (isStreaming) 1 else 0
        if (target > 0) {
            listState.animateScrollToItem(target - 1)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachImage(uri.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Top Model & History Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ModelSelectorDropdown(
                    models = enabledModels,
                    providers = providers,
                    selectedModelId = selectedModelId,
                    onSelect = onSelectModel,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("chat_new_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = strings.newChat)
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("chat_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = strings.allChats)
                    }
                }
            }
        }

        if (isStreaming) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Message Stream
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (enabledModels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.AutoAwesome,
                        title = strings.noModelsAvailable,
                        subtitle = strings.onboardingSubtitle,
                        actionLabel = strings.connectFirstApi,
                        onAction = onNavigateToApiManager
                    )
                }
            } else if (messages.isEmpty() && !isStreaming) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Forum,
                        title = strings.chatEmptyTitle,
                        subtitle = strings.chatEmptySubtitle
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        ChatBubble(
                            message = msg,
                            isUser = isUser,
                            onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                            onEditResend = if (isUser) {
                                {
                                    editingMessage = msg
                                    editBuffer = msg.content
                                }
                            } else null,
                            onContinue = if (!isUser && !msg.isError && !isStreaming) {
                                { onContinueResponse(msg) }
                            } else null
                        )
                    }

                    if (isStreaming) {
                        item(key = "streaming_bubble") {
                            NovaCard(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = strings.streamingLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                if (streamingContent.isNotEmpty()) {
                                    MarkdownText(markdown = streamingContent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pending Image Preview
        if (pendingImageUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = pendingImageUri,
                    contentDescription = strings.attachImage,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = strings.attachImage,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onAttachImage(null) }) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = strings.attachImage)
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(strings.chatPlaceholder) },
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!isStreaming && inputText.isNotBlank()) {
                                onSendMessage(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                Spacer(Modifier.width(6.dp))

                if (isStreaming) {
                    IconButton(
                        onClick = onStopStreaming,
                        modifier = Modifier.testTag("chat_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = strings.stop,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() || pendingImageUri != null) {
                                onSendMessage(inputText)
                                inputText = ""
                            }
                        },
                        enabled = enabledModels.isNotEmpty() && (inputText.isNotBlank() || pendingImageUri != null),
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = strings.send,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ChatHistorySheet(
            folders = folders,
            conversations = conversations,
            activeConversationId = activeConversationId,
            onSelectConversation = {
                onSelectConversation(it)
                showHistorySheet = false
            },
            onCreateFolder = onCreateFolder,
            onDeleteFolder = onDeleteFolder,
            onRenameConversation = onRenameConversation,
            onToggleArchive = onToggleArchiveConversation,
            onMoveToFolder = onMoveConversationToFolder,
            onDeleteConversation = onDeleteConversation,
            onDismiss = { showHistorySheet = false }
        )
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text(strings.editAndResend) },
            text = {
                OutlinedTextField(
                    value = editBuffer,
                    onValueChange = { editBuffer = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditAndResend(msg, editBuffer)
                        editingMessage = null
                    }
                ) { Text(strings.send) }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    isUser: Boolean,
    onCopy: () -> Unit,
    onEditResend: (() -> Unit)?,
    onContinue: (() -> Unit)?
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(if (isUser) 0.88f else 0.96f),
            shape = RoundedCornerShape(16.dp),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer
                isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                when {
                    message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                }
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser && message.modelName.isNotBlank()) {
                    Text(
                        text = message.modelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (message.attachmentUri != null) {
                    AsyncImage(
                        model = message.attachmentUri,
                        contentDescription = strings.attachImage,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    MarkdownText(markdown = message.content)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val metaParts = buildList {
                        message.latencyMs?.let { add("${it}ms") }
                        if (message.inputTokens != null || message.outputTokens != null) {
                            add("${message.inputTokens ?: 0}↑ ${message.outputTokens ?: 0}↓")
                        }
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = strings.copy,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (onEditResend != null) {
                            IconButton(onClick = onEditResend) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = strings.editAndResend,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onContinue != null) {
                            TextButton(onClick = onContinue) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(strings.continueResponse, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatHistorySheet(
    folders: List<ChatFolderEntity>,
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    onSelectConversation: (Long) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onRenameConversation: (ConversationEntity, String) -> Unit,
    onToggleArchive: (ConversationEntity) -> Unit,
    onMoveToFolder: (ConversationEntity, Long?) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameBuffer by remember { mutableStateOf("") }
    var movingConv by remember { mutableStateOf<ConversationEntity?>(null) }

    val filtered = remember(conversations, search, selectedFolderId, showArchived) {
        conversations.filter { conv ->
            val archiveMatch = conv.isArchived == showArchived
            val folderMatch = selectedFolderId == null || conv.folderId == selectedFolderId
            val queryMatch = search.isBlank() || conv.title.contains(search, ignoreCase = true)
            archiveMatch && folderMatch && queryMatch
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.allChats, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { showNewFolderDialog = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = strings.createFolder)
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.search) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !showArchived && selectedFolderId == null,
                        onClick = {
                            showArchived = false
                            selectedFolderId = null
                        },
                        label = { Text(strings.allChats) }
                    )
                }
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = {
                            showArchived = true
                            selectedFolderId = null
                        },
                        label = { Text(strings.archivedChats) }
                    )
                }
                items(folders, key = { it.id }) { folder ->
                    FilterChip(
                        selected = selectedFolderId == folder.id && !showArchived,
                        onClick = {
                            showArchived = false
                            selectedFolderId = folder.id
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(folder.name) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    NovaCard(
                        onClick = { onSelectConversation(conv.id) },
                        borderColor = if (conv.id == activeConversationId) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = strings.navMore)
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.renameChat) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            renamingConv = conv
                                            renameBuffer = conv.title
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.moveToFolder) },
                                        leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            movingConv = conv
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (conv.isArchived) strings.unarchiveChat else strings.archiveChat)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (conv.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onToggleArchive(conv)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.delete) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteConversation(conv.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(strings.createFolder) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(strings.folderName) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(newFolderName)
                        newFolderName = ""
                        showNewFolderDialog = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    renamingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text(strings.renameChat) },
            text = {
                OutlinedTextField(
                    value = renameBuffer,
                    onValueChange = { renameBuffer = it },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameConversation(conv, renameBuffer)
                        renamingConv = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text(strings.cancel) }
            }
        )
    }

    movingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { movingConv = null },
            title = { Text(strings.moveToFolder) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            onMoveToFolder(conv, null)
                            movingConv = null
                        }
                    ) { Text(strings.noFolder) }
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    onMoveToFolder(conv, folder.id)
                                    movingConv = null
                                }
                            ) { Text(folder.name) }
                            IconButton(onClick = { onDeleteFolder(folder.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingConv = null }) { Text(strings.close) }
            }
        )
    }
}
