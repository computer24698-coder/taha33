package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.ModelTraining
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemeMode
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.NovaStrings
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApiManagerScreen
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ModelExplorerScreen
import com.example.ui.screens.PromptLibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolboxScreen
import com.example.ui.theme.NovaAiStudioTheme
import kotlinx.coroutines.launch

object NovaRoutes {
    const val DASHBOARD = "dashboard"
    const val CHAT = "chat"
    const val ARENA = "arena"
    const val API_MANAGER = "api_manager"
    const val MODEL_EXPLORER = "model_explorer"
    const val TOOLBOX = "toolbox"
    const val PROMPT_LIBRARY = "prompt_library"
    const val USAGE_ANALYTICS = "usage_analytics"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

private data class NavItem(
    val route: String,
    val icon: ImageVector,
    val label: (NovaStrings) -> String
)

private val ALL_NAV_ITEMS = listOf(
    NavItem(NovaRoutes.DASHBOARD, Icons.Rounded.Dashboard) { it.navDashboard },
    NavItem(NovaRoutes.CHAT, Icons.Rounded.Forum) { it.navChat },
    NavItem(NovaRoutes.ARENA, Icons.Rounded.CompareArrows) { it.navArena },
    NavItem(NovaRoutes.API_MANAGER, Icons.Rounded.Api) { it.navApiManager },
    NavItem(NovaRoutes.MODEL_EXPLORER, Icons.Rounded.ModelTraining) { it.navModelExplorer },
    NavItem(NovaRoutes.TOOLBOX, Icons.Rounded.Build) { it.navToolbox },
    NavItem(NovaRoutes.PROMPT_LIBRARY, Icons.Rounded.Bookmarks) { it.navPromptLibrary },
    NavItem(NovaRoutes.USAGE_ANALYTICS, Icons.Rounded.Analytics) { it.navUsageAnalytics },
    NavItem(NovaRoutes.SETTINGS, Icons.Rounded.Settings) { it.navSettings },
    NavItem(NovaRoutes.ABOUT, Icons.Rounded.Info) { it.navAbout }
)

private val BOTTOM_NAV_ITEMS = listOf(
    NavItem(NovaRoutes.DASHBOARD, Icons.Rounded.Dashboard) { it.navDashboard },
    NavItem(NovaRoutes.CHAT, Icons.Rounded.Forum) { it.navChat },
    NavItem(NovaRoutes.ARENA, Icons.Rounded.CompareArrows) { it.navArena },
    NavItem(NovaRoutes.TOOLBOX, Icons.Rounded.Build) { it.navToolbox }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaApp(viewModel: NovaViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val allModels by viewModel.allModels.collectAsStateWithLifecycle()
    val enabledModels by viewModel.enabledModels.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val selectedChatModelId by viewModel.selectedChatModelId.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val streamingContent by viewModel.streamingContent.collectAsStateWithLifecycle()
    val pendingChatImageUri by viewModel.pendingChatImageUri.collectAsStateWithLifecycle()
    val testingIds by viewModel.testingProviderIds.collectAsStateWithLifecycle()
    val fetchingIds by viewModel.fetchingProviderIds.collectAsStateWithLifecycle()
    val arenaSelectedIds by viewModel.arenaSelectedModelIds.collectAsStateWithLifecycle()
    val arenaColumns by viewModel.arenaColumns.collectAsStateWithLifecycle()
    val toolboxState by viewModel.toolboxState.collectAsStateWithLifecycle()
    val prompts by viewModel.prompts.collectAsStateWithLifecycle()
    val usageLogs by viewModel.usageLogs.collectAsStateWithLifecycle()
    val uiFeedback by viewModel.uiFeedback.collectAsStateWithLifecycle()

    NovaAiStudioTheme(
        themeMode = settings.themeMode,
        language = settings.language
    ) {
        val strings = LocalStrings.current
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: NovaRoutes.DASHBOARD
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        var isRailCollapsed by remember { mutableStateOf(false) }

        LaunchedEffect(uiFeedback) {
            uiFeedback?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.consumeFeedback()
            }
        }

        fun navigateTo(route: String) {
            if (currentRoute != route) {
                navController.navigate(route) {
                    popUpTo(NovaRoutes.DASHBOARD) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        val currentTitle = ALL_NAV_ITEMS.firstOrNull { it.route == currentRoute }?.label?.invoke(strings)
            ?: strings.appName

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            val appScaffold: @Composable () -> Unit = {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        if (isWideScreen) {
                                            isRailCollapsed = !isRailCollapsed
                                        } else {
                                            scope.launch { drawerState.open() }
                                        }
                                    },
                                    modifier = Modifier.testTag("nav_menu_button")
                                ) {
                                    Icon(
                                        imageVector = if (isWideScreen && !isRailCollapsed) {
                                            Icons.Rounded.MenuOpen
                                        } else {
                                            Icons.Rounded.Menu
                                        },
                                        contentDescription = strings.navMore
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { navigateTo(NovaRoutes.API_MANAGER) },
                                    modifier = Modifier.testTag("topbar_api_button")
                                ) {
                                    Icon(Icons.Rounded.Api, contentDescription = strings.navApiManager)
                                }
                                IconButton(
                                    onClick = { navigateTo(NovaRoutes.SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = strings.navSettings)
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            NavigationBar {
                                BOTTOM_NAV_ITEMS.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = { navigateTo(item.route) },
                                        icon = { Icon(item.icon, contentDescription = item.label(strings)) },
                                        label = { Text(item.label(strings), maxLines = 1) }
                                    )
                                }
                                NavigationBarItem(
                                    selected = BOTTOM_NAV_ITEMS.none { it.route == currentRoute },
                                    onClick = { scope.launch { drawerState.open() } },
                                    icon = { Icon(Icons.Rounded.Menu, contentDescription = strings.navMore) },
                                    label = { Text(strings.navMore, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        NavHost(
                            navController = navController,
                            startDestination = NovaRoutes.DASHBOARD
                        ) {
                            composable(NovaRoutes.DASHBOARD) {
                                DashboardScreen(
                                    providers = providers,
                                    enabledModels = enabledModels,
                                    conversations = conversations,
                                    prompts = prompts,
                                    usageLogs = usageLogs,
                                    themeMode = settings.themeMode,
                                    language = settings.language,
                                    onToggleTheme = {
                                        val next = if (settings.themeMode == AppThemeMode.DARK) {
                                            AppThemeMode.LIGHT
                                        } else {
                                            AppThemeMode.DARK
                                        }
                                        viewModel.setThemeMode(next)
                                    },
                                    onToggleLanguage = {
                                        val next = if (settings.language == AppLanguage.FA) {
                                            AppLanguage.EN
                                        } else {
                                            AppLanguage.FA
                                        }
                                        viewModel.setLanguage(next)
                                    },
                                    onNavigateToChat = { convId ->
                                        if (convId == null) viewModel.startNewChat()
                                        else viewModel.selectConversation(convId)
                                        navigateTo(NovaRoutes.CHAT)
                                    },
                                    onNavigateToApiManager = { navigateTo(NovaRoutes.API_MANAGER) },
                                    onNavigateToArena = { navigateTo(NovaRoutes.ARENA) },
                                    onNavigateToToolbox = { navigateTo(NovaRoutes.TOOLBOX) },
                                    onNavigateToPrompts = { navigateTo(NovaRoutes.PROMPT_LIBRARY) }
                                )
                            }

                            composable(NovaRoutes.CHAT) {
                                ChatScreen(
                                    providers = providers,
                                    enabledModels = enabledModels,
                                    selectedModelId = selectedChatModelId,
                                    folders = folders,
                                    conversations = conversations,
                                    activeConversationId = activeConversationId,
                                    messages = activeMessages,
                                    isStreaming = isChatStreaming,
                                    streamingContent = streamingContent,
                                    pendingImageUri = pendingChatImageUri,
                                    onSelectModel = viewModel::selectChatModel,
                                    onSelectConversation = viewModel::selectConversation,
                                    onNewChat = viewModel::startNewChat,
                                    onSendMessage = { text -> viewModel.sendChatMessage(text, strings.rateLimitExceeded) },
                                    onStopStreaming = viewModel::stopChatGeneration,
                                    onAttachImage = viewModel::setPendingChatImage,
                                    onEditAndResend = { msg, text ->
                                        viewModel.editAndResendUserMessage(msg, text, strings.rateLimitExceeded)
                                    },
                                    onContinueResponse = { msg ->
                                        viewModel.continueIncompleteResponse(msg, strings.rateLimitExceeded)
                                    },
                                    onCreateFolder = viewModel::createFolder,
                                    onDeleteFolder = viewModel::deleteFolder,
                                    onRenameConversation = viewModel::renameConversation,
                                    onToggleArchiveConversation = viewModel::toggleArchiveConversation,
                                    onMoveConversationToFolder = viewModel::moveConversationToFolder,
                                    onDeleteConversation = viewModel::deleteConversation,
                                    onNavigateToApiManager = { navigateTo(NovaRoutes.API_MANAGER) }
                                )
                            }

                            composable(NovaRoutes.ARENA) {
                                ArenaScreen(
                                    providers = providers,
                                    enabledModels = enabledModels,
                                    selectedModelIds = arenaSelectedIds,
                                    columns = arenaColumns,
                                    onToggleModel = viewModel::toggleArenaModel,
                                    onSendToAll = { prompt -> viewModel.runArenaPrompt(prompt, strings.rateLimitExceeded) },
                                    onMarkBest = viewModel::markArenaBest,
                                    onCritique = { targetId, critic ->
                                        viewModel.critiqueArenaResponse(targetId, critic, strings.rateLimitExceeded)
                                    },
                                    onNavigateToApiManager = { navigateTo(NovaRoutes.API_MANAGER) }
                                )
                            }

                            composable(NovaRoutes.API_MANAGER) {
                                ApiManagerScreen(
                                    providers = providers,
                                    allModels = allModels,
                                    testingIds = testingIds,
                                    fetchingIds = fetchingIds,
                                    onSaveProvider = viewModel::saveProvider,
                                    onRemoveKey = viewModel::removeProviderKey,
                                    onToggleEnabled = viewModel::toggleProviderEnabled,
                                    onDeleteProvider = viewModel::deleteProvider,
                                    onTestConnection = { id -> viewModel.testProvider(id) },
                                    onFetchModels = viewModel::fetchModels
                                )
                            }

                            composable(NovaRoutes.MODEL_EXPLORER) {
                                ModelExplorerScreen(
                                    providers = providers,
                                    allModels = allModels,
                                    onUpdateModel = viewModel::updateModel,
                                    onSetDefaultModel = viewModel::setDefaultModel,
                                    onDeleteModel = viewModel::deleteModel,
                                    onAddManualModel = viewModel::addManualModel,
                                    onNavigateToApiManager = { navigateTo(NovaRoutes.API_MANAGER) }
                                )
                            }

                            composable(NovaRoutes.TOOLBOX) {
                                ToolboxScreen(
                                    providers = providers,
                                    enabledModels = enabledModels,
                                    selectedModelId = selectedChatModelId,
                                    language = settings.language,
                                    state = toolboxState,
                                    onSelectModel = viewModel::selectChatModel,
                                    onSelectTool = viewModel::selectTool,
                                    onInputChanged = viewModel::updateToolboxInput,
                                    onLanguageChanged = viewModel::updateToolboxLanguage,
                                    onToneChanged = viewModel::updateToolboxTone,
                                    onAttachTextFile = viewModel::attachTextFile,
                                    onAttachAudioFile = viewModel::attachAudioFile,
                                    onAttachImageUri = viewModel::setToolboxImageUri,
                                    onRunTool = { model -> viewModel.runToolbox(model, strings.rateLimitExceeded) },
                                    onToggleAudioPlayback = viewModel::toggleAudioPlayback,
                                    onOpenOutputInChat = { output ->
                                        viewModel.openTextInNewChat(output)
                                        navigateTo(NovaRoutes.CHAT)
                                    },
                                    onNavigateToApiManager = { navigateTo(NovaRoutes.API_MANAGER) }
                                )
                            }

                            composable(NovaRoutes.PROMPT_LIBRARY) {
                                PromptLibraryScreen(
                                    prompts = prompts,
                                    hasEnabledModel = enabledModels.isNotEmpty(),
                                    onSavePrompt = viewModel::savePrompt,
                                    onToggleFavorite = viewModel::toggleFavoritePrompt,
                                    onDeletePrompt = viewModel::deletePrompt,
                                    onRunPromptInChat = { resolvedPrompt ->
                                        viewModel.openPromptInNewChat(resolvedPrompt, strings.rateLimitExceeded)
                                        navigateTo(NovaRoutes.CHAT)
                                    }
                                )
                            }

                            composable(NovaRoutes.USAGE_ANALYTICS) {
                                AnalyticsScreen(usageLogs = usageLogs)
                            }

                            composable(NovaRoutes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetLanguage = viewModel::setLanguage,
                                    onSetTimeoutSec = viewModel::setTimeoutSec,
                                    onSetDailyLimit = viewModel::setDailyLimit,
                                    onSetPerMinuteLimit = viewModel::setPerMinuteLimit,
                                    onWipeAllKeys = { viewModel.wipeAllApiKeys(strings.actionCompleted) },
                                    onClearChatHistory = { viewModel.clearChatHistory(strings.actionCompleted) },
                                    onClearUsageLogs = { viewModel.clearUsageLogs(strings.actionCompleted) }
                                )
                            }

                            composable(NovaRoutes.ABOUT) {
                                AboutScreen()
                            }
                        }
                    }
                }
            }

            if (isWideScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = !isRailCollapsed) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            Spacer(Modifier.height(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = strings.appName,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(12.dp))
                            ALL_NAV_ITEMS.forEach { item ->
                                NavigationRailItem(
                                    selected = currentRoute == item.route,
                                    onClick = { navigateTo(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label(strings)) },
                                    label = { Text(item.label(strings), maxLines = 1) }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        appScaffold()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = strings.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = strings.tagline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                ALL_NAV_ITEMS.forEach { item ->
                                    NavigationDrawerItem(
                                        label = { Text(item.label(strings)) },
                                        selected = currentRoute == item.route,
                                        icon = { Icon(item.icon, contentDescription = null) },
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTo(item.route)
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    content = appScaffold
                )
            }
        }
    }
}
