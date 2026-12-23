package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AgentLogRecord
import com.example.model.ApprovalRequest
import com.example.model.UiState
import com.example.model.WorkflowRecord
import com.example.ui.theme.Amber500
import com.example.ui.theme.Cyan500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.Obsidian950
import com.example.ui.theme.Rose500

@Composable
fun DashboardScreen(
    workflowsState: UiState<List<WorkflowRecord>>,
    approvalsState: UiState<List<ApprovalRequest>>,
    logsState: UiState<List<AgentLogRecord>>,
    isExecuting: Boolean,
    onRunSalesDemo: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenApprovals: () -> Unit,
    onInspectWorkflow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val workflows = (workflowsState as? UiState.Success)?.data.orEmpty()
    val approvals = (approvalsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()

    val totalWorkflows = workflows.size
    val activeWorkflows = workflows.count { it.status in setOf("RUNNING", "PENDING", "AWAITING_APPROVAL") }
    val completedWorkflows = workflows.count { it.status == "COMPLETED" }
    val failedWorkflows = workflows.count { it.status == "FAILED" }
    val pendingApprovals = approvals.count { it.status == "PENDING" }
    val finishedCount = completedWorkflows + failedWorkflows
    val successRate = if (finishedCount == 0) "—" else "${((completedWorkflows * 100.0) / finishedCount).toInt()}%"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_workspace_hero_1797606165400),
                    contentDescription = "Enterprise automation command center",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Obsidian950.copy(alpha = 0.94f),
                                    Obsidian950.copy(alpha = 0.72f),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "AgentOps Command Center",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "8 specialized Gemini agents • Hybrid RAG • HITL approval gates",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRunSalesDemo,
                                enabled = !isExecuting,
                                colors = ButtonDefaults.buttonColors(containerColor = Indigo600),
                                modifier = Modifier.testTag("run_sales_demo_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Run Sales Demo", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Sales Demo", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenWorkspace,
                                modifier = Modifier.testTag("open_workspace_button"),
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Workspace", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Task", color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (workflowsState is UiState.Loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        } else if (workflowsState is UiState.Error) {
            item {
                Text(
                    text = workflowsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricKpiCard(
                        title = "Total Workflows",
                        value = totalWorkflows.toString(),
                        subtitle = "$activeWorkflows active / paused",
                        icon = Icons.Outlined.AccountTree,
                        accent = Indigo500,
                        modifier = Modifier.weight(1f),
                    )
                    MetricKpiCard(
                        title = "Completed",
                        value = completedWorkflows.toString(),
                        subtitle = "Success rate: $successRate",
                        icon = Icons.Outlined.CheckCircle,
                        accent = Emerald500,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricKpiCard(
                        title = "Pending Approvals",
                        value = pendingApprovals.toString(),
                        subtitle = if (pendingApprovals > 0) "Tap to review actions" else "Queue clear",
                        icon = Icons.Outlined.Gavel,
                        accent = Amber500,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenApprovals,
                    )
                    MetricKpiCard(
                        title = "Failed / Errors",
                        value = failedWorkflows.toString(),
                        subtitle = "${logs.size} agent traces logged",
                        icon = if (failedWorkflows > 0) Icons.Outlined.ErrorOutline else Icons.Outlined.Speed,
                        accent = if (failedWorkflows > 0) Rose500 else Cyan500,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Text(
                text = "Recent Workflow Executions",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (workflows.isEmpty() && workflowsState is UiState.Success) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = "No workflows yet",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Text("No workflows executed yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tap 'Run Sales Demo' above to execute the full multi-agent quarterly sales report + manager email approval pipeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(workflows.take(6), key = { it.id }) { wf ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { onInspectWorkflow(wf.id) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = wf.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(status = wf.status)
                            Text(
                                text = "${wf.selectedAgents.size} agents • ${wf.tokenCount} tok",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Inspect workflow",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (logs.isNotEmpty()) {
            item {
                Text(
                    text = "Live Agent Activity Pulse",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(logs.take(5), key = { it.id }) { log ->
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
                        Text(
                            text = log.agentName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        StatusPill(status = log.status)
                    }
                    Text(
                        text = log.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
