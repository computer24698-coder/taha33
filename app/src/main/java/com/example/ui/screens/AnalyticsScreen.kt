package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UsageLogEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NovaCard
import com.example.ui.i18n.LocalStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsScreen(
    usageLogs: List<UsageLogEntity>
) {
    val strings = LocalStrings.current
    var monthlyMode by remember { mutableStateOf(false) }

    val totalRequests = usageLogs.size
    val successCount = usageLogs.count { it.isSuccess }
    val errorLogs = remember(usageLogs) { usageLogs.filter { !it.isSuccess }.take(15) }
    val hasTokens = usageLogs.any { it.inputTokens != null || it.outputTokens != null }
    val totalInTokens = usageLogs.sumOf { it.inputTokens ?: 0 }
    val totalOutTokens = usageLogs.sumOf { it.outputTokens ?: 0 }
    val hasCost = usageLogs.any { it.estimatedCostUsd != null }
    val totalCost = usageLogs.sumOf { it.estimatedCostUsd ?: 0.0 }
    val avgLatency = if (usageLogs.isNotEmpty()) usageLogs.map { it.latencyMs }.average().toLong() else 0L

    val byProvider = remember(usageLogs) {
        usageLogs.groupBy { it.providerName }
            .mapValues { (_, list) ->
                list.size to list.sumOf { (it.inputTokens ?: 0) + (it.outputTokens ?: 0) }
            }
            .toList()
            .sortedByDescending { it.second.first }
    }

    val byModel = remember(usageLogs) {
        usageLogs.groupBy { it.modelName }
            .mapValues { (_, list) ->
                Triple(
                    list.size,
                    list.map { it.latencyMs }.average().toLong(),
                    list.sumOf { (it.inputTokens ?: 0) + (it.outputTokens ?: 0) }
                )
            }
            .toList()
            .sortedByDescending { it.second.first }
    }

    val chartBuckets = remember(usageLogs, monthlyMode) {
        val pattern = if (monthlyMode) "yyyy-MM" else "MM-dd"
        val fmt = SimpleDateFormat(pattern, Locale.US)
        usageLogs.groupBy { fmt.format(Date(it.timestamp)) }
            .mapValues { it.value.size }
            .toList()
            .sortedBy { it.first }
            .takeLast(8)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.analyticsSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (usageLogs.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Analytics,
                    title = strings.navUsageAnalytics,
                    subtitle = strings.noUsageDataYet
                )
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(
                            label = strings.totalRequests,
                            value = "$totalRequests ($successCount OK)",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.avgLatency,
                            value = "${avgLatency}ms",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(
                            label = "${strings.inputTokens} / ${strings.outputTokens}",
                            value = if (hasTokens) "$totalInTokens / $totalOutTokens" else strings.unknown,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.approxCost,
                            value = if (hasCost) {
                                "~$${String.format(Locale.US, "%.4f", totalCost)} (${strings.estimated})"
                            } else {
                                strings.unknown
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Chart Card
            item {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (monthlyMode) strings.monthlyUsage else strings.dailyUsage,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !monthlyMode,
                                onClick = { monthlyMode = false },
                                label = { Text(strings.dailyUsage, style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = monthlyMode,
                                onClick = { monthlyMode = true },
                                label = { Text(strings.monthlyUsage, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    UsageBarChart(buckets = chartBuckets)
                }
            }

            // Provider Breakdown
            item {
                NovaCard {
                    Text(strings.usageByProvider, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    byProvider.forEach { (prov, stats) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(prov, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${stats.first} req" + if (stats.second > 0) " • ${stats.second} tok" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Model Breakdown
            item {
                NovaCard {
                    Text(strings.usageByModel, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    byModel.forEach { (modelName, stats) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(modelName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                text = "${stats.first} req • ${stats.second}ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Errors Log
            item {
                Text(strings.recentErrors, style = MaterialTheme.typography.titleMedium)
            }
            if (errorLogs.isEmpty()) {
                item {
                    NovaCard {
                        Text(
                            text = strings.noErrorsRecorded,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            } else {
                items(errorLogs, key = { it.id }) { err ->
                    NovaCard(
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = "${err.providerName} • ${err.modelName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = err.errorMessage ?: "Unknown error",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    NovaCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun UsageBarChart(buckets: List<Pair<String, Int>>) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (buckets.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (buckets.isEmpty()) return@Canvas
            val slotWidth = size.width / buckets.size
            val barWidth = (slotWidth * 0.52f).coerceAtMost(48.dp.toPx())
            buckets.forEachIndexed { index, (_, count) ->
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val barHeight = (count.toFloat() / maxVal.toFloat()) * size.height
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            buckets.forEach { (label, count) ->
                Column {
                    Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = barColor)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
