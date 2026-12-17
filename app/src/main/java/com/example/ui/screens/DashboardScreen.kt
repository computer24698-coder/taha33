package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.UsageLogEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemeMode
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings

@Composable
fun DashboardScreen(
    providers: List<ApiProviderEntity>,
    enabledModels: List<AiModelEntity>,
    conversations: List<ConversationEntity>,
    prompts: List<PromptTemplateEntity>,
    usageLogs: List<UsageLogEntity>,
    themeMode: AppThemeMode,
    language: AppLanguage,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onNavigateToChat: (Long?) -> Unit,
    onNavigateToApiManager: () -> Unit,
    onNavigateToArena: () -> Unit,
    onNavigateToToolbox: () -> Unit,
    onNavigateToPrompts: () -> Unit
) {
    val strings = LocalStrings.current
    val activeApis = providers.count { it.isEnabled }
    val totalReqs = usageLogs.size
    val totalTokens = usageLogs.sumOf { (it.inputTokens ?: 0) + (it.outputTokens ?: 0) }
    val hasTokensReported = usageLogs.any { it.inputTokens != null || it.outputTokens != null }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nova_hero_1797516637325),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x880A0B14),
                                    Color(0xDF0A0B14)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x339181FF)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFFB5A9FF),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFEAE7FF)
                                )
                            }
                        }

                        Row {
                            IconButton(
                                onClick = onToggleLanguage,
                                modifier = Modifier.testTag("dashboard_lang_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = strings.languageLabel,
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("dashboard_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (themeMode == AppThemeMode.LIGHT) {
                                        Icons.Rounded.DarkMode
                                    } else {
                                        Icons.Rounded.LightMode
                                    },
                                    contentDescription = strings.themeMode,
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (language == AppLanguage.FA) {
                                "$activeApis ${strings.activeApis} • ${enabledModels.size} ${strings.activeModels}"
                            } else {
                                "$activeApis ${strings.activeApis} • ${enabledModels.size} ${strings.activeModels}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC5CAE9)
                        )
                    }
                }
            }
        }

        // Onboarding CTA if no API connected
        if (providers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Hub,
                    title = strings.onboardingTitle,
                    subtitle = strings.onboardingSubtitle,
                    actionLabel = strings.connectFirstApi,
                    onAction = onNavigateToApiManager
                )
            }
        }

        // Metrics Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = strings.activeApis,
                        value = activeApis.toString(),
                        icon = Icons.Rounded.Api,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToApiManager
                    )
                    MetricTile(
                        title = strings.activeModels,
                        value = enabledModels.size.toString(),
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToChat.let { { it(null) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = strings.totalRequests,
                        value = totalReqs.toString(),
                        icon = Icons.Rounded.ChatBubbleOutline,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = strings.totalTokens,
                        value = if (hasTokensReported) totalTokens.toString() else strings.unknown,
                        icon = Icons.Rounded.Hub,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Button(
                        onClick = { onNavigateToChat(null) },
                        modifier = Modifier.testTag("quick_new_chat")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.newChat)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onNavigateToApiManager,
                        modifier = Modifier.testTag("quick_add_api")
                    ) {
                        Icon(Icons.Rounded.Api, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addApi)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onNavigateToArena,
                        modifier = Modifier.testTag("quick_arena")
                    ) {
                        Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.openArena)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onNavigateToToolbox,
                        modifier = Modifier.testTag("quick_toolbox")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.openToolbox)
                    }
                }
            }
        }

        // Recent Conversations
        item {
            Text(
                text = strings.recentConversations,
                style = MaterialTheme.typography.titleMedium
            )
        }
        val recentConvs = conversations.filter { !it.isArchived }.take(4)
        if (recentConvs.isEmpty()) {
            item {
                NovaCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                    Text(
                        text = strings.noConversationsYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(recentConvs, key = { it.id }) { conv ->
                NovaCard(onClick = { onNavigateToChat(conv.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Favorite Prompts
        val favPrompts = prompts.filter { it.isFavorite }.take(4)
        if (favPrompts.isNotEmpty()) {
            item {
                Text(
                    text = strings.favoritePrompts,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(favPrompts, key = { it.id }) { prompt ->
                NovaCard(onClick = onNavigateToPrompts) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = prompt.title,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = prompt.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    NovaCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
