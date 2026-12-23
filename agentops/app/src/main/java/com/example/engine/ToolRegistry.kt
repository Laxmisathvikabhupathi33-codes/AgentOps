package com.example.engine

import com.example.model.BusinessToolSpec

data class ToolExecutionOutput(
    val toolName: String,
    val executed: Boolean,
    val sandboxed: Boolean,
    val statusMessage: String,
)

class ToolRegistry {

    val registeredTools: List<BusinessToolSpec> = listOf(
        BusinessToolSpec(
            name = "knowledge_search",
            description = "Hybrid keyword + semantic search across indexed enterprise documents with citation extraction.",
            inputSchemaSummary = "{ query: String, department?: String, topK: Int }",
            permissionRequired = "knowledge:read",
            requiresHumanApproval = false,
            riskLevel = "LOW",
        ),
        BusinessToolSpec(
            name = "data_stats_analyzer",
            description = "Parses structured CSV/JSON datasets, computes statistics, QoQ deltas, and z-score anomalies.",
            inputSchemaSummary = "{ datasetIds: List<String> }",
            permissionRequired = "analytics:compute",
            requiresHumanApproval = false,
            riskLevel = "LOW",
        ),
        BusinessToolSpec(
            name = "generate_report_export",
            description = "Compiles executive summary, citations, and metrics into shareable Markdown/CSV report output.",
            inputSchemaSummary = "{ workflowId: String, format: 'MARKDOWN'|'CSV' }",
            permissionRequired = "reports:write",
            requiresHumanApproval = false,
            riskLevel = "LOW",
        ),
        BusinessToolSpec(
            name = "send_email",
            description = "Prepares and dispatches business summary emails to managers or stakeholders (sandboxed when SMTP credentials are absent).",
            inputSchemaSummary = "{ to: Email, subject: String, body: String, idempotencyKey: String }",
            permissionRequired = "comms:email:send",
            requiresHumanApproval = true,
            riskLevel = "HIGH",
        ),
        BusinessToolSpec(
            name = "create_calendar_event",
            description = "Schedules follow-up executive review meetings on the configured workspace calendar.",
            inputSchemaSummary = "{ title: String, attendees: List<Email>, durationMin: Int }",
            permissionRequired = "calendar:write",
            requiresHumanApproval = true,
            riskLevel = "MEDIUM",
        ),
        BusinessToolSpec(
            name = "update_erp_record",
            description = "Updates enterprise ledger, ticket escalation, or compliance status records.",
            inputSchemaSummary = "{ recordId: String, fieldUpdates: Map<String, String> }",
            permissionRequired = "erp:record:write",
            requiresHumanApproval = true,
            riskLevel = "CRITICAL",
        ),
    )

    fun isAllowlisted(toolName: String): Boolean = registeredTools.any { it.name == toolName }

    fun getSpec(toolName: String): BusinessToolSpec? = registeredTools.find { it.name == toolName }

    fun executeApprovedTool(
        toolName: String,
        targetRecipient: String,
        idempotencyKey: String,
    ): ToolExecutionOutput {
        val spec = getSpec(toolName)
            ?: return ToolExecutionOutput(
                toolName = toolName,
                executed = false,
                sandboxed = true,
                statusMessage = "Blocked: '$toolName' is not in the governed tool allowlist.",
            )

        // Note: External SMTP/Calendar/ERP providers run in explicit development sandbox mode
        // so the app never falsely claims an external email or ERP mutation hit a live third-party server.
        val recipientDisplay = targetRecipient.ifBlank { "configured stakeholder" }
        return when (spec.name) {
            "send_email" -> ToolExecutionOutput(
                toolName = spec.name,
                executed = true,
                sandboxed = true,
                statusMessage = "Approved & recorded in sandboxed SMTP outbox for $recipientDisplay (idempotency: $idempotencyKey). Configure SMTP relay in production to dispatch externally.",
            )
            "create_calendar_event" -> ToolExecutionOutput(
                toolName = spec.name,
                executed = true,
                sandboxed = true,
                statusMessage = "Approved & staged calendar invite for $recipientDisplay in local integration ledger (idempotency: $idempotencyKey).",
            )
            "update_erp_record" -> ToolExecutionOutput(
                toolName = spec.name,
                executed = true,
                sandboxed = true,
                statusMessage = "Approved & logged governed record update in sandbox audit ledger (idempotency: $idempotencyKey).",
            )
            else -> ToolExecutionOutput(
                toolName = spec.name,
                executed = true,
                sandboxed = false,
                statusMessage = "Executed internal tool '${spec.name}' successfully.",
            )
        }
    }
}
