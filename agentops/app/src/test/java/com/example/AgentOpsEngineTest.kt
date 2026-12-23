package com.example

import com.example.engine.DataAnalysisEngine
import com.example.engine.EvaluationEngine
import com.example.engine.RagEngine
import com.example.engine.ToolRegistry
import com.example.model.KnowledgeDocument
import com.example.model.RetrievalConfidence
import com.example.model.WorkflowRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AgentOpsEngineTest {

    private val sampleDocs = listOf(
        KnowledgeDocument(
            id = "doc_sales",
            title = "Q4_Enterprise_Sales_Report.csv",
            fileType = "CSV",
            department = "Sales & Revenue",
            accessLevel = "INTERNAL",
            contentText = """
                Product,Region,Q3_Revenue,Q4_Revenue,Units_Sold,Margin_Pct
                Nexus AI Orchestrator,North America,420000,595000,340,78.5
                VectorVault RAG Enterprise,EMEA,285000,412000,260,81.2
                FlowSync Connectors,APAC,160000,142000,145,66.4
            """.trimIndent(),
            status = "INDEXED",
        ),
        KnowledgeDocument(
            id = "doc_policy",
            title = "Sales_Manager_Communication_Policy.txt",
            fileType = "TXT",
            department = "Governance & Compliance",
            accessLevel = "INTERNAL",
            contentText = """
                [Page 1] All email summaries sent to Sarah Lin (Sales Manager) require Human-in-the-Loop approval.
                [Page 2] SOC2 Type II audit logs require idempotency keys on every approved action.
            """.trimIndent(),
            status = "INDEXED",
        ),
        KnowledgeDocument(
            id = "doc_complaints",
            title = "Customer_Complaints_Triage_Log.csv",
            fileType = "CSV",
            department = "Customer Success",
            accessLevel = "CONFIDENTIAL",
            contentText = """
                Ticket_ID,Account,Severity,Category,Summary
                TKT-901,Apex Bank,CRITICAL,Latency,P99 RAG retrieval exceeded 4.2s
                TKT-904,Vanguard Health,CRITICAL,Access Control,SSO role mapping reset
            """.trimIndent(),
            status = "INDEXED",
        ),
    )

    @Test
    fun `rag hybrid search retrieves cited chunks and respects department filter`() {
        val rag = RagEngine()
        val result = rag.hybridSearch(
            query = "Sarah Lin sales manager email approval policy",
            documents = sampleDocs,
            chunkSize = 400,
            chunkOverlap = 50,
            departmentFilter = "Governance & Compliance",
        )
        assertTrue(result.results.isNotEmpty())
        assertEquals("Sales_Manager_Communication_Policy.txt", result.results.first().chunk.documentName)
        assertTrue(result.confidence != RetrievalConfidence.INSUFFICIENT)
    }

    @Test
    fun `data analysis engine computes quarterly sales growth and anomalies`() {
        val dataEngine = DataAnalysisEngine()
        val summary = dataEngine.analyzeDatasets(sampleDocs)
        assertNotNull(summary.chartData)
        assertTrue(summary.narrativeMarkdown.contains("Nexus AI Orchestrator"))
        assertTrue(summary.narrativeMarkdown.contains("FlowSync Connectors"))
        assertTrue(summary.chartJson.contains("Q4 vs Q3 Revenue"))
    }

    @Test
    fun `tool registry enforces allowlist and human approval on sensitive tools`() {
        val registry = ToolRegistry()
        assertTrue(registry.isAllowlisted("send_email"))
        assertFalse(registry.isAllowlisted("arbitrary_shell_exec"))
        assertTrue(registry.getSpec("send_email")?.requiresHumanApproval == true)
        assertFalse(registry.getSpec("knowledge_search")?.requiresHumanApproval == true)
    }

    @Test
    fun `evaluation engine produces measured metrics across benchmark cases`() {
        val rag = RagEngine()
        val eval = EvaluationEngine(rag)
        val run = eval.runMeasuredEvaluation(
            userId = "test_user",
            documents = sampleDocs,
            workflows = listOf(
                WorkflowRecord(
                    id = "wf_1",
                    status = "COMPLETED",
                    selectedAgents = listOf("planner", "data_analysis", "action"),
                    qaScore = 95L,
                    durationMs = 1800L,
                    tokenCount = 1200L,
                )
            ),
            chunkSize = 450,
            chunkOverlap = 80,
        )
        assertEquals(5L, run.totalCases)
        assertTrue(run.passedCases >= 4L)
        assertTrue(run.retrievalPrecision > 0.5)
        assertTrue(run.citationCorrectness >= 0.8)
    }
}
