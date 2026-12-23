package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class WorkflowRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val taskCategory: String = "CUSTOM",
    val status: String = "PENDING",
    val activeNode: String = "request_analyzer",
    val selectedAgents: List<String> = emptyList(),
    val completedNodes: List<String> = emptyList(),
    val failedNodes: List<String> = emptyList(),
    val planSummary: String = "",
    val executiveReport: String = "",
    val citations: List<String> = emptyList(),
    val chartJson: String = "",
    val errorMessage: String = "",
    val tokenCount: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
    val durationMs: Long = 0L,
    val qaVerified: Boolean = false,
    val qaScore: Long = 0L,
    val retryCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(200),
        "prompt" to prompt.take(4000),
        "taskCategory" to taskCategory.take(80),
        "status" to status,
        "activeNode" to activeNode.take(60),
        "selectedAgents" to selectedAgents.take(10),
        "completedNodes" to completedNodes.take(15),
        "failedNodes" to failedNodes.take(15),
        "planSummary" to planSummary.take(4000),
        "executiveReport" to executiveReport.take(20000),
        "citations" to citations.take(25),
        "chartJson" to chartJson.take(10000),
        "errorMessage" to errorMessage.take(1500),
        "tokenCount" to tokenCount.coerceAtLeast(0L),
        "estimatedCostUsd" to estimatedCostUsd.coerceAtLeast(0.0),
        "durationMs" to durationMs.coerceAtLeast(0L),
        "qaVerified" to qaVerified,
        "qaScore" to qaScore.coerceIn(0L, 100L),
        "retryCount" to retryCount.coerceIn(0L, 5L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AgentLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workflowId: String = "",
    val agentId: String = "",
    val agentName: String = "",
    val nodeName: String = "",
    val status: String = "COMPLETED",
    val summary: String = "",
    val toolsUsed: List<String> = emptyList(),
    val citations: List<String> = emptyList(),
    val latencyMs: Long = 0L,
    val tokensUsed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "workflowId" to workflowId.take(128),
        "agentId" to agentId.take(60),
        "agentName" to agentName.take(80),
        "nodeName" to nodeName.take(60),
        "status" to status,
        "summary" to summary.take(4000),
        "toolsUsed" to toolsUsed.take(10),
        "citations" to citations.take(10),
        "latencyMs" to latencyMs.coerceAtLeast(0L),
        "tokensUsed" to tokensUsed.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class KnowledgeDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileType: String = "TXT",
    val department: String = "Operations",
    val accessLevel: String = "INTERNAL",
    val contentHash: String = "",
    val contentText: String = "",
    val keywords: List<String> = emptyList(),
    val chunkCount: Long = 1L,
    val status: String = "INDEXED",
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(200),
        "fileType" to fileType,
        "department" to department.take(80),
        "accessLevel" to accessLevel,
        "contentHash" to contentHash.take(128),
        "contentText" to contentText.take(50000),
        "keywords" to keywords.take(30),
        "chunkCount" to chunkCount.coerceIn(1L, 500L),
        "status" to status,
        "sizeBytes" to sizeBytes.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ApprovalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workflowId: String = "",
    val toolName: String = "",
    val requestingAgent: String = "",
    val actionTitle: String = "",
    val actionDetails: String = "",
    val targetRecipient: String = "",
    val riskLevel: String = "HIGH",
    val status: String = "PENDING",
    val idempotencyKey: String = "",
    val executionResult: String = "",
    val decisionNote: String = "",
    val executed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "workflowId" to workflowId.take(128),
        "toolName" to toolName.take(80),
        "requestingAgent" to requestingAgent.take(80),
        "actionTitle" to actionTitle.take(200),
        "actionDetails" to actionDetails.take(6000),
        "targetRecipient" to targetRecipient.take(200),
        "riskLevel" to riskLevel,
        "status" to "PENDING",
        "idempotencyKey" to idempotencyKey.take(128),
        "executionResult" to executionResult.take(2000),
        "decisionNote" to decisionNote.take(500),
        "executed" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class EvaluationRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val datasetName: String = "",
    val totalCases: Long = 0L,
    val passedCases: Long = 0L,
    val agentSelectionAccuracy: Double = 0.0,
    val retrievalPrecision: Double = 0.0,
    val retrievalRecall: Double = 0.0,
    val faithfulnessScore: Double = 0.0,
    val citationCorrectness: Double = 0.0,
    val avgLatencyMs: Long = 0L,
    val totalTokens: Long = 0L,
    val summaryNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "datasetName" to datasetName.take(120),
        "totalCases" to totalCases.coerceAtLeast(1L),
        "passedCases" to passedCases.coerceIn(0L, totalCases.coerceAtLeast(1L)),
        "agentSelectionAccuracy" to agentSelectionAccuracy.coerceIn(0.0, 1.0),
        "retrievalPrecision" to retrievalPrecision.coerceIn(0.0, 1.0),
        "retrievalRecall" to retrievalRecall.coerceIn(0.0, 1.0),
        "faithfulnessScore" to faithfulnessScore.coerceIn(0.0, 1.0),
        "citationCorrectness" to citationCorrectness.coerceIn(0.0, 1.0),
        "avgLatencyMs" to avgLatencyMs.coerceAtLeast(0L),
        "totalTokens" to totalTokens.coerceAtLeast(0L),
        "summaryNotes" to summaryNotes.take(3000),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "workspace",
    val userId: String = "",
    val preferredModel: String = "gemini-4-hydrogen",
    val chunkSize: Long = 450L,
    val chunkOverlap: Long = 80L,
    val requireApprovalForEmail: Boolean = true,
    val allowWebResearch: Boolean = false,
    val customInstructions: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "preferredModel" to preferredModel.take(80),
        "chunkSize" to chunkSize.coerceIn(100L, 2000L),
        "chunkOverlap" to chunkOverlap.coerceIn(0L, 500L),
        "requireApprovalForEmail" to requireApprovalForEmail,
        "allowWebResearch" to allowWebResearch,
        "customInstructions" to customInstructions.take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
