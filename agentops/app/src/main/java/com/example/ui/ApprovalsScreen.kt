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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalRequest
import com.example.model.UiState
import com.example.ui.theme.Emerald500
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.Rose500

@Composable
fun ApprovalsScreen(
    approvalsState: UiState<List<ApprovalRequest>>,
    isExecuting: Boolean,
    onResolveApproval: (ApprovalRequest, Boolean, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allApprovals = (approvalsState as? UiState.Success)?.data.orEmpty()
    val pending = allApprovals.filter { it.status == "PENDING" }
    val history = allApprovals.filter { it.status != "PENDING" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Human-in-the-Loop Approval Center", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Sensitive external actions are paused at durable checkpoints until explicitly authorized.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Text("Pending Authorizations (${pending.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (pending.isEmpty()) {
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
                        imageVector = Icons.Outlined.Gavel,
                        contentDescription = "No pending approvals",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Text("No actions awaiting approval", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Requests to send emails, modify ERP records, or schedule meetings will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(pending, key = { it.id }) { req ->
                var note by remember(req.id) { mutableStateOf("") }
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
                        Text(
                            text = req.actionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(status = req.riskLevel)
                    }
                    Text(
                        text = "Agent: ${req.requestingAgent} • Tool: ${req.toolName} • Key: ${req.idempotencyKey}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = req.actionDetails, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Reviewer note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onResolveApproval(req, true, note.ifBlank { "Approved by operator" }) },
                            enabled = !isExecuting,
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald500),
                            modifier = Modifier.testTag("approve_action_${req.id}"),
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Approve & Execute")
                        }
                        OutlinedButton(
                            onClick = { onResolveApproval(req, false, note.ifBlank { "Rejected by operator" }) },
                            enabled = !isExecuting,
                            modifier = Modifier.testTag("reject_action_${req.id}"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Reject", tint = Rose500, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reject", color = Rose500)
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text("Decision Audit History (${history.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(history, key = { it.id }) { req ->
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = req.actionTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusPill(status = req.status)
                    }
                    if (req.executionResult.isNotBlank()) {
                        Text(text = req.executionResult, style = MaterialTheme.typography.bodySmall)
                    }
                    if (req.decisionNote.isNotBlank()) {
                        Text(
                            text = "Note: ${req.decisionNote}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
