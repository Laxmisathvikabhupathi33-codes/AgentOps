package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.ToolRegistry
import com.example.model.AgentLogRecord
import com.example.model.AgentRole
import com.example.model.ChartDataSeries
import com.example.model.ChartMetricBar
import com.example.model.EvaluationRun
import com.example.model.UiState
import com.example.model.UserSettings
import com.example.model.WorkflowRecord
import com.example.ui.theme.Cyan500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo500
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.Rose500

@Composable
fun GovernanceScreen(
    workflows: List<WorkflowRecord>,
    logs: List<AgentLogRecord>,
    evaluationsState: UiState<List<EvaluationRun>>,
    settings: UserSettings,
    toolRegistry: ToolRegistry,
    userEmail: String,
    onRunEvaluation: () -> Unit,
    onSaveSettings: (UserSettings) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Agents", "Analytics", "Settings")

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            tabs.forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                    modifier = Modifier.testTag("gov_tab_${label.lowercase()}"),
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        when (selectedTab) {
            0 -> AgentsTab(logs = logs, toolRegistry = toolRegistry)
            1 -> AnalyticsEvalTab(
                workflows = workflows,
                evaluations = (evaluationsState as? UiState.Success)?.data.orEmpty(),
                onRunEvaluation = onRunEvaluation,
            )
            2 -> SettingsTab(
                settings = settings,
                userEmail = userEmail,
                onSaveSettings = onSaveSettings,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun AgentsTab(
    logs: List<AgentLogRecord>,
    toolRegistry: ToolRegistry,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Registered Enterprise Agents (8)", style = MaterialTheme.typography.titleLarge)
        }
        items(AgentRole.entries, key = { it.id }) { role ->
            val agentLogs = logs.filter { it.agentId == role.id }
            val completedCount = agentLogs.count { it.status == "COMPLETED" }
            val errorCount = agentLogs.count { it.status == "FAILED" }
            val latest = agentLogs.firstOrNull()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.SmartToy, contentDescription = role.displayName, tint = Indigo500, modifier = Modifier.size(20.dp))
                        Column {
                            Text(role.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(role.roleTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusPill(status = latest?.status ?: "READY")
                }
                Text(role.description, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "Tasks completed: $completedCount • Errors: $errorCount • Tools: ${role.allowedTools.joinToString(", ")}",
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        item {
            Text("Governed Tool Registry (${toolRegistry.registeredTools.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(toolRegistry.registeredTools, key = { it.name }) { tool ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Build, contentDescription = tool.name, modifier = Modifier.size(16.dp), tint = Cyan500)
                        Text(tool.name, style = MonoCodeStyle)
                    }
                    StatusPill(status = if (tool.requiresHumanApproval) "HITL_${tool.riskLevel}" else "AUTO_SAFE")
                }
                Text(tool.description, style = MaterialTheme.typography.bodySmall)
                Text("Schema: ${tool.inputSchemaSummary}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AnalyticsEvalTab(
    workflows: List<WorkflowRecord>,
    evaluations: List<EvaluationRun>,
    onRunEvaluation: () -> Unit,
) {
    val totalTokens = workflows.sumOf { it.tokenCount }
    val totalCost = workflows.sumOf { it.estimatedCostUsd }
    val avgDurationMs = if (workflows.isEmpty()) 0L else workflows.map { it.durationMs }.average().toLong()
    val errorRate = if (workflows.isEmpty()) 0.0 else (workflows.count { it.status == "FAILED" } * 100.0) / workflows.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Total Tokens",
                    value = totalTokens.toString(),
                    subtitle = "Est. cost: $${String.format("%.4f", totalCost)}",
                    icon = Icons.Outlined.Memory,
                    accent = Indigo500,
                    modifier = Modifier.weight(1f),
                )
                MetricKpiCard(
                    title = "Avg Latency",
                    value = "${avgDurationMs}ms",
                    subtitle = "Error rate: ${String.format("%.1f%%", errorRate)}",
                    icon = Icons.Outlined.Timer,
                    accent = if (errorRate > 15.0) Rose500 else Emerald500,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (workflows.isNotEmpty()) {
            item {
                val categoryCounts = workflows.groupingBy { it.taskCategory }.eachCount()
                BarComparisonChart(
                    series = ChartDataSeries(
                        title = "Workflows by Business Category",
                        subtitle = "Measured across ${workflows.size} persisted runs",
                        bars = categoryCounts.entries.map {
                            ChartMetricBar(label = it.key, value = it.value.toDouble(), unit = " runs")
                        },
                    )
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("RAG & Agent Evaluation", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = onRunEvaluation,
                    modifier = Modifier.testTag("run_evaluation_button"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Run evaluation", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Run Benchmark")
                }
            }
        }

        if (evaluations.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Assessment, contentDescription = "Evaluation", tint = Indigo500)
                        Text("No measured evaluation runs yet", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Tap 'Run Benchmark' to execute our 5-case enterprise RAG & agent routing evaluation suite.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(evaluations, key = { it.id }) { run ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(run.datasetName, style = MaterialTheme.typography.titleMedium)
                        StatusPill(status = "${run.passedCases}/${run.totalCases} PASSED")
                    }
                    Text(
                        text = "Precision: ${pct(run.retrievalPrecision)} • Recall: ${pct(run.retrievalRecall)} • Citations: ${pct(run.citationCorrectness)} • Faithfulness: ${pct(run.faithfulnessScore)}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Agent Selection Accuracy: ${pct(run.agentSelectionAccuracy)} • Avg Latency: ${run.avgLatencyMs}ms",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(run.summaryNotes, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    settings: UserSettings,
    userEmail: String,
    onSaveSettings: (UserSettings) -> Unit,
    onSignOut: () -> Unit,
) {
    var preferredModel by remember(settings.preferredModel) { mutableStateOf(settings.preferredModel) }
    var chunkSize by remember(settings.chunkSize) { mutableStateOf(settings.chunkSize.toFloat()) }
    var chunkOverlap by remember(settings.chunkOverlap) { mutableStateOf(settings.chunkOverlap.toFloat()) }
    var requireApproval by remember(settings.requireApprovalForEmail) { mutableStateOf(settings.requireApprovalForEmail) }
    var allowWebResearch by remember(settings.allowWebResearch) { mutableStateOf(settings.allowWebResearch) }
    var customInstructions by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Gemini Model Provider (Firebase AI Logic)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Attested via Firebase App Check — no client-side API key exposed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash").forEach { modelId ->
                        FilterChip(
                            selected = preferredModel == modelId,
                            onClick = { preferredModel = modelId },
                            label = { Text(modelId.removePrefix("gemini-"), maxLines = 1) },
                        )
                    }
                }

                Text("RAG Chunk Size: ${chunkSize.toInt()} chars", style = MonoCodeStyle)
                Slider(
                    value = chunkSize,
                    onValueChange = { chunkSize = it },
                    valueRange = 200f..1200f,
                )

                Text("RAG Chunk Overlap: ${chunkOverlap.toInt()} chars", style = MonoCodeStyle)
                Slider(
                    value = chunkOverlap,
                    onValueChange = { chunkOverlap = it },
                    valueRange = 0f..300f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require Human Approval Gate", style = MaterialTheme.typography.titleMedium)
                        Text("Pause before external email/ERP actions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = requireApproval, onCheckedChange = { requireApproval = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow Web Research Context", style = MaterialTheme.typography.titleMedium)
                        Text("Permit Research Agent external context hints", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = allowWebResearch, onCheckedChange = { allowWebResearch = it })
                }

                OutlinedTextField(
                    value = customInstructions,
                    onValueChange = { customInstructions = it },
                    label = { Text("Workspace Custom Instructions") },
                    placeholder = { Text("e.g., Always format executive summaries with bullet points and cite filenames.") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                preferredModel = preferredModel,
                                chunkSize = chunkSize.toLong(),
                                chunkOverlap = chunkOverlap.toLong(),
                                requireApprovalForEmail = requireApproval,
                                allowWebResearch = allowWebResearch,
                                customInstructions = customInstructions,
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_settings_button"),
                ) {
                    Text("Save Configuration")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Signed-in Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = userEmail.ifBlank { "Google Authenticated Workspace" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}

private fun pct(v: Double): String = "${(v * 100).toInt()}%"
