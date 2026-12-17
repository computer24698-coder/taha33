package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.AppThemeMode
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTimeoutSec: (Int) -> Unit,
    onSetDailyLimit: (Int) -> Unit,
    onSetPerMinuteLimit: (Int) -> Unit,
    onWipeAllKeys: () -> Unit,
    onClearChatHistory: () -> Unit,
    onClearUsageLogs: () -> Unit
) {
    val strings = LocalStrings.current
    var confirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmTitle by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NovaCard {
                Text(strings.appearanceSection, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Text(strings.themeMode, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.DARK,
                        onClick = { onSetThemeMode(AppThemeMode.DARK) },
                        label = { Text(strings.themeDark) }
                    )
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.LIGHT,
                        onClick = { onSetThemeMode(AppThemeMode.LIGHT) },
                        label = { Text(strings.themeLight) }
                    )
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(AppThemeMode.SYSTEM) },
                        label = { Text(strings.themeSystem) }
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.FA,
                        onClick = { onSetLanguage(AppLanguage.FA) },
                        label = { Text("فارسی (RTL)") },
                        modifier = Modifier.testTag("lang_fa_chip")
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                }
            }
        }

        item {
            NovaCard {
                Text(strings.networkAndSafetySection, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))

                Text("${strings.requestTimeoutSec}: ${settings.requestTimeoutSec}s")
                Slider(
                    value = settings.requestTimeoutSec.toFloat(),
                    onValueChange = { onSetTimeoutSec(it.roundToInt()) },
                    valueRange = 15f..120f
                )

                Text("${strings.dailyRequestLimit}: ${settings.dailyRequestLimit}")
                Slider(
                    value = settings.dailyRequestLimit.toFloat(),
                    onValueChange = { onSetDailyLimit(it.roundToInt()) },
                    valueRange = 20f..1000f
                )

                Text("${strings.perMinuteLimit}: ${settings.perMinuteLimit}")
                Slider(
                    value = settings.perMinuteLimit.toFloat(),
                    onValueChange = { onSetPerMinuteLimit(it.roundToInt()) },
                    valueRange = 3f..60f
                )
            }
        }

        item {
            NovaCard {
                Text(strings.securitySection, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.deleteAllApiKeysDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        confirmTitle = strings.deleteAllApiKeys
                        confirmAction = onWipeAllKeys
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.KeyOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.deleteAllApiKeys)
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        confirmTitle = strings.clearChatHistory
                        confirmAction = onClearChatHistory
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.clearChatHistory)
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        confirmTitle = strings.clearUsageLogs
                        confirmAction = onClearUsageLogs
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.clearUsageLogs)
                }
            }
        }
    }

    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(confirmTitle) },
            text = { Text(strings.deleteAllApiKeysDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        action()
                        confirmAction = null
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun AboutScreen() {
    val strings = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NovaCard {
                Image(
                    painter = painterResource(id = R.drawable.img_nova_hero_1797516637325),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.tagline} • ${strings.versionLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = strings.aboutDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            NovaCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.securityHighlightsTitle, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• AES-256-GCM encryption via Android Keystore for stored API keys\n" +
                        "• Zero hardcoded credentials; keys never logged to console\n" +
                        "• Configurable request timeouts and daily/per-minute rate caps\n" +
                        "• Local SQLite (Room) persistence with instant key wipe control",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            NovaCard {
                Text(strings.supportedFormatsTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• OpenAI Compatible (OpenAI, OpenRouter, Groq, DeepSeek, Ollama)\n" +
                        "• Google Gemini REST & Streaming SSE\n" +
                        "• Anthropic Messages API & SSE\n" +
                        "• Custom REST Adapter with configurable auth, headers, and JSON params",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
