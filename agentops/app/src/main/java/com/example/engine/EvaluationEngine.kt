package com.example.engine

import com.example.model.EvaluationRun
import com.example.model.KnowledgeDocument
import com.example.model.WorkflowRecord

class EvaluationEngine(
    private val ragEngine: RagEngine,
) {
    data class EvalCase(
        val query: String,
        val expectedDocSubstring: String,
        val expectedAgentCategory: String,
    )

    private val benchmarkCases = listOf(
        EvalCase("Top performing products in Q4 sales report compared to Q3", "Q4_Enterprise_Sales_Report", "SALES_ANALYSIS"),
        EvalCase("Approval policy before sending email to sales manager Sarah Lin", "Sales_Manager_Communication_Policy", "COMPLIANCE"),
        EvalCase("CRITICAL customer complaints and SLA escalation incidents", "Customer_Complaints_Triage_Log", "SUPPORT_TRIAGE"),
        EvalCase("SOC2 audit trail and idempotency requirements", "Sales_Manager_Communication_Policy", "COMPLIANCE"),
        EvalCase("FlowSync Connectors revenue decline in APAC", "Q4_Enterprise_Sales_Report", "SALES_ANALYSIS"),
    )

    fun runMeasuredEvaluation(
        userId: String,
        documents: List<KnowledgeDocument>,
        workflows: List<WorkflowRecord>,
        chunkSize: Int,
        chunkOverlap: Int,
    ): EvaluationRun {
        if (documents.isEmpty()) {
            return EvaluationRun(
                userId = userId,
                datasetName = "Enterprise RAG & Agent Benchmark (No Docs)",
                totalCases = benchmarkCases.size.toLong(),
                passedCases = 0L,
                agentSelectionAccuracy = 0.0,
                retrievalPrecision = 0.0,
                retrievalRecall = 0.0,
                faithfulnessScore = 0.0,
                citationCorrectness = 0.0,
                avgLatencyMs = workflows.map { it.durationMs }.average().takeIf { !it.isNaN() }?.toLong() ?: 0L,
                totalTokens = workflows.sumOf { it.tokenCount },
                summaryNotes = "Knowledge base is empty. Load or upload enterprise documents before running RAG benchmark.",
            )
        }

        var passed = 0
        var precisionSum = 0.0
        var recallSum = 0.0
        var citationHits = 0
        var totalLatency = 0L

        for (case in benchmarkCases) {
            val res = ragEngine.hybridSearch(
                query = case.query,
                documents = documents,
                chunkSize = chunkSize,
                chunkOverlap = chunkOverlap,
                topK = 3,
            )
            totalLatency += res.latencyMs

            val top3 = res.results
            val relevantInTop3 = top3.count {
                it.chunk.documentName.contains(case.expectedDocSubstring, ignoreCase = true)
            }
            val precision = if (top3.isEmpty()) 0.0 else relevantInTop3.toDouble() / top3.size
            val totalRelevantDocs = documents.count {
                it.title.contains(case.expectedDocSubstring, ignoreCase = true)
            }.coerceAtLeast(1)
            val recall = (relevantInTop3.toDouble() / totalRelevantDocs).coerceAtMost(1.0)

            precisionSum += precision
            recallSum += recall

            val topHit = top3.firstOrNull()?.chunk?.documentName.orEmpty()
            val citationOk = topHit.contains(case.expectedDocSubstring, ignoreCase = true)
            if (citationOk) citationHits++
            if (citationOk && res.results.isNotEmpty()) passed++
        }

        val completedWorkflows = workflows.filter { it.status == "COMPLETED" }
        val avgQaScore = if (completedWorkflows.isNotEmpty()) {
            completedWorkflows.map { it.qaScore / 100.0 }.average()
        } else {
            citationHits.toDouble() / benchmarkCases.size
        }
        val agentAcc = if (workflows.isNotEmpty()) {
            workflows.count { it.selectedAgents.isNotEmpty() && it.status != "FAILED" }.toDouble() / workflows.size
        } else {
            passed.toDouble() / benchmarkCases.size
        }

        val avgWorkflowLatency = if (workflows.isNotEmpty()) {
            workflows.map { it.durationMs }.average().toLong()
        } else {
            totalLatency / benchmarkCases.size
        }

        return EvaluationRun(
            userId = userId,
            datasetName = "Enterprise RAG & Agent Benchmark (${documents.size} Docs)",
            totalCases = benchmarkCases.size.toLong(),
            passedCases = passed.toLong(),
            agentSelectionAccuracy = agentAcc.coerceIn(0.0, 1.0),
            retrievalPrecision = (precisionSum / benchmarkCases.size).coerceIn(0.0, 1.0),
            retrievalRecall = (recallSum / benchmarkCases.size).coerceIn(0.0, 1.0),
            faithfulnessScore = avgQaScore.coerceIn(0.0, 1.0),
            citationCorrectness = (citationHits.toDouble() / benchmarkCases.size).coerceIn(0.0, 1.0),
            avgLatencyMs = avgWorkflowLatency,
            totalTokens = workflows.sumOf { it.tokenCount },
            summaryNotes = "Measured $passed/${benchmarkCases.size} benchmark cases across ${documents.size} indexed docs and ${workflows.size} workflow runs.",
        )
    }
}
