package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.model.AgentLogRecord
import com.example.model.GraphNodeSpec
import com.example.model.WorkflowGraphSpec
import com.example.model.WorkflowRecord
import com.example.ui.theme.MonoCodeStyle

@Composable
fun VisualizerScreen(
    workflows: List<WorkflowRecord>,
    logs: List<AgentLogRecord>,
    selectedWorkflowId: String?,
    onSelectWorkflow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeWorkflow = workflows.find { it.id == selectedWorkflowId } ?: workflows.firstOrNull()
    var selectedNode by remember { mutableStateOf<GraphNodeSpec>(WorkflowGraphSpec.nodes.first()) }
    val nodeLogs = remember(logs, activeWorkflow?.id, selectedNode.id) {
        logs.filter { it.workflowId == activeWorkflow?.id && it.nodeName == selectedNode.id }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("StateGraph Workflow Visualizer", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Tap any node to inspect conditional routing, checkpoints, and agent execution logs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (workflows.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    workflows.take(8).forEach { wf ->
                        FilterChip(
                            selected = wf.id == activeWorkflow?.id,
                            onClick = { onSelectWorkflow(wf.id) },
                            label = { Text("${wf.title.take(22)} (${wf.status})", maxLines = 1) },
                        )
                    }
                }
            }
        }

        item {
            WorkflowNodeGraphCanvas(
                workflow = activeWorkflow,
                selectedNodeId = selectedNode.id,
                onSelectNode = { selectedNode = it },
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = selectedNode.label, style = MaterialTheme.typography.titleMedium)
                    val nodeStatus = when {
                        activeWorkflow == null -> "IDLE"
                        selectedNode.id in activeWorkflow.failedNodes -> "FAILED"
                        selectedNode.id == activeWorkflow.activeNode && activeWorkflow.status in setOf("RUNNING", "AWAITING_APPROVAL") -> activeWorkflow.status
                        selectedNode.id in activeWorkflow.completedNodes -> "COMPLETED"
                        else -> "SKIPPED_OR_PENDING"
                    }
                    StatusPill(status = nodeStatus)
                }
                Text(
                    text = "Node ID: ${selectedNode.id} • Conditional Branch: ${selectedNode.isConditionalBranch} • Interrupt Gate: ${selectedNode.isInterruptGate}",
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (nodeLogs.isEmpty()) {
                    Text(
                        text = if (activeWorkflow == null) "Run a workflow to see live node execution traces."
                        else "No execution record for this node in the selected workflow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(nodeLogs, key = { it.id }) { log ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(log.agentName, style = MaterialTheme.typography.labelLarge)
                    Text("${log.latencyMs}ms", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                }
                Text(log.summary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
