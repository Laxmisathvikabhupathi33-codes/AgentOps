package com.example.ui

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.OrchestrationProgress
import com.example.model.AgentLogRecord
import com.example.model.ApprovalRequest
import com.example.model.ChartDataSeries
import com.example.model.WorkflowRecord
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo500
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.Rose500

@Composable
fun WorkspaceScreen(
    workflows: List<WorkflowRecord>,
    logs: List<AgentLogRecord>,
    approvals: List<ApprovalRequest>,
    selectedWorkflowId: String?,
    liveProgress: OrchestrationProgress?,
    isExecuting: Boolean,
    parseChart: (String) -> ChartDataSeries?,
    onSelectWorkflow: (String) -> Unit,
    onSubmitPrompt: (String) -> Unit,
    onResolveApproval: (ApprovalRequest, Boolean, String) -> Unit,
    onIngestFile: (String, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf("") }

    val activeWorkflow = workflows.find { it.id == selectedWorkflowId } ?: workflows.firstOrNull()
    val workflowLogs = remember(logs, activeWorkflow?.id) {
        if (activeWorkflow == null) emptyList()
        else logs.filter { it.workflowId == activeWorkflow.id }.reversed()
    }
    val pendingApproval = remember(approvals, activeWorkflow?.id) {
        approvals.firstOrNull { it.workflowId == activeWorkflow?.id && it.status == "PENDING" }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var displayName = "uploaded_document.txt"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (text.isNotBlank()) {
                    val ext = displayName.substringAfterLast('.', "TXT").uppercase()
                    val fileType = if (ext in setOf("PDF", "DOCX", "TXT", "CSV", "XLSX", "JSON")) ext else "TXT"
                    onIngestFile(displayName, fileType, "Workspace Upload", "INTERNAL", text)
                }
            }
        }
    }

    val quickTemplates = listOf(
        "Quarterly Sales & Email" to "Analyze the uploaded quarterly sales report, identify the top-performing products, compare sales with the previous quarter, prepare an executive summary and draft an email to the sales manager.",
        "Triage Customer Complaints" to "Review customer complaints and categorize them by urgency, highlighting any CRITICAL SLA incidents.",
        "Compliance Audit Report" to "Search company documents and prepare a compliance governance report citing policy sections.",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "AI Automation Workspace",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickTemplates.forEach { (label, fullPrompt) ->
                        FilterChip(
                            selected = promptText == fullPrompt,
                            onClick = { promptText = fullPrompt },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("template_chip_${label.lowercase().replace(" ", "_")}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text("Describe your business task (e.g., analyze quarterly sales, categorize complaints, draft stakeholder summary)...")
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_prompt_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch(arrayOf("text/*", "application/json", "text/csv")) },
                        modifier = Modifier.testTag("attach_file_button"),
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = "Attach file", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Attach File", maxLines = 1)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val toRun = promptText
                            if (toRun.isNotBlank()) {
                                onSubmitPrompt(toRun)
                            }
                        },
                        enabled = !isExecuting && promptText.isNotBlank(),
                        modifier = Modifier.testTag("run_workflow_button"),
                    ) {
                        if (isExecuting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Running...", maxLines = 1)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute workflow", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Execute", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (isExecuting && liveProgress != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Indigo500.copy(alpha = 0.12f))
                        .border(1.dp, Indigo500.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Active Node: ${liveProgress.activeNode}",
                            style = MonoCodeStyle,
                            color = Indigo500,
                        )
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                    Text(text = liveProgress.statusText, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    if (liveProgress.streamingReport.isNotBlank()) {
                        Text(
                            text = liveProgress.streamingReport.takeLast(500),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
                            label = { Text(wf.title.take(26), maxLines = 1) },
                        )
                    }
                }
            }
        }

        if (activeWorkflow != null) {
            // Inline Human-in-the-Loop Approval Gate when paused
            if (pendingApproval != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Amber500.copy(alpha = 0.12f))
                            .border(1.dp, Amber500.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Gavel, contentDescription = "Approval required", tint = Amber500)
                            Text(
                                text = "Human Approval Required (${pendingApproval.toolName})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = pendingApproval.actionDetails,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onResolveApproval(pendingApproval, true, "Approved inline from AI Workspace")
                                },
                                enabled = !isExecuting,
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald500),
                                modifier = Modifier.testTag("workspace_approve_button"),
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Approve & Resume")
                            }
                            OutlinedButton(
                                onClick = {
                                    onResolveApproval(pendingApproval, false, "Rejected inline from AI Workspace")
                                },
                                enabled = !isExecuting,
                                modifier = Modifier.testTag("workspace_reject_button"),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Reject", tint = Rose500, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reject", color = Rose500)
                            }
                        }
                    }
                }
            }

            // Task Plan Preview
            if (activeWorkflow.planSummary.isNotBlank()) {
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
                            Text("Task Plan & Dynamic Agents", style = MaterialTheme.typography.titleMedium)
                            StatusPill(status = activeWorkflow.status)
                        }
                        Text(
                            text = "Agents: ${activeWorkflow.selectedAgents.joinToString(" → ")}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = activeWorkflow.planSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Native Chart from Data Analysis Agent
            val chartSeries = parseChart(activeWorkflow.chartJson)
            if (chartSeries != null) {
                item {
                    BarComparisonChart(series = chartSeries)
                }
            }

            // Final Report + Export
            if (activeWorkflow.executiveReport.isNotBlank()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.Verified, contentDescription = "QA Verified", tint = Emerald500, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (activeWorkflow.qaVerified) "Executive Report (QA ${activeWorkflow.qaScore}/100)" else "Interim Report",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, activeWorkflow.title)
                                        putExtra(Intent.EXTRA_TEXT, activeWorkflow.executiveReport)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Export Executive Report"))
                                },
                                modifier = Modifier.testTag("export_report_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Export report", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export")
                            }
                        }
                        Text(
                            text = activeWorkflow.executiveReport,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (activeWorkflow.citations.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Verified Source Citations",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                activeWorkflow.citations.forEach { cite ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.Description, contentDescription = "Citation", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(text = cite, style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (workflowLogs.isNotEmpty()) {
                item {
                    Text("Agent Execution Trace", style = MaterialTheme.typography.titleMedium)
                }
                items(workflowLogs, key = { it.id }) { log ->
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
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = "${log.agentName} • ${log.nodeName}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${log.latencyMs}ms • ${log.tokensUsed} tok",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(text = log.summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
