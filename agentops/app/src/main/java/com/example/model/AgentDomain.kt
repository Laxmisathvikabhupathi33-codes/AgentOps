package com.example.model

enum class AgentRole(
    val id: String,
    val displayName: String,
    val roleTitle: String,
    val description: String,
    val nodeId: String,
    val allowedTools: List<String>,
) {
    SUPERVISOR(
        id = "supervisor",
        displayName = "Supervisor Agent",
        roleTitle = "Orchestrator & Router",
        description = "Understands user intent, classifies task category, dynamically selects required agents, manages retries, and coordinates checkpoints.",
        nodeId = "supervisor",
        allowedTools = listOf("route_agents", "checkpoint_state"),
    ),
    PLANNING(
        id = "planner",
        displayName = "Planning Agent",
        roleTitle = "Task Decomposition",
        description = "Breaks complex requests into ordered subtasks with dependency tracking, complexity estimation, and replanning.",
        nodeId = "task_planner",
        allowedTools = listOf("build_execution_dag"),
    ),
    RESEARCH(
        id = "research",
        displayName = "Research Agent",
        roleTitle = "Hybrid RAG & Context",
        description = "Searches internal company documents with hybrid BM25 + semantic retrieval, reranks chunks, and preserves verifiable citations.",
        nodeId = "research_agent",
        allowedTools = listOf("knowledge_search"),
    ),
    DATA_ANALYSIS(
        id = "data_analysis",
        displayName = "Data Analysis Agent",
        roleTitle = "Quantitative & Anomaly Analytics",
        description = "Parses CSV/JSON datasets, computes KPIs, period-over-period growth, top performers, z-score anomalies, and chart series.",
        nodeId = "data_analysis_agent",
        allowedTools = listOf("data_stats_analyzer"),
    ),
    DOCUMENT(
        id = "document",
        displayName = "Document Processing Agent",
        roleTitle = "Extraction & Synthesis",
        description = "Reads uploaded business files, extracts entities, invoices, and policy clauses, and compares multi-document deltas.",
        nodeId = "document_agent",
        allowedTools = listOf("document_extractor"),
    ),
    ACTION(
        id = "action",
        displayName = "Action / Tool Agent",
        roleTitle = "Governed Execution",
        description = "Prepares external actions (email drafts, calendar events, ERP updates) and gates sensitive actions behind Human Approval.",
        nodeId = "tool_execution_agent",
        allowedTools = listOf("send_email", "create_calendar_event", "update_erp_record"),
    ),
    QUALITY_ASSURANCE(
        id = "qa",
        displayName = "Quality Assurance Agent",
        roleTitle = "Verification & Faithfulness",
        description = "Verifies subtask completion, validates math and citations against retrieved evidence, and flags unsupported claims.",
        nodeId = "quality_assurance",
        allowedTools = listOf("citation_verifier"),
    ),
    REPORTING(
        id = "reporting",
        displayName = "Reporting Agent",
        roleTitle = "Executive Synthesis",
        description = "Compiles agent outputs into executive summaries, structured business reports, and shareable exports.",
        nodeId = "report_generator",
        allowedTools = listOf("generate_report_export"),
    ),
}

data class GraphNodeSpec(
    val id: String,
    val label: String,
    val shortLabel: String,
    val layer: Int,
    val lane: Float, // 0f = left, 0.5f = center, 1f = right
    val isConditionalBranch: Boolean = false,
    val isInterruptGate: Boolean = false,
)

data class GraphEdgeSpec(
    val from: String,
    val to: String,
    val label: String = "",
    val isConditional: Boolean = false,
)

object WorkflowGraphSpec {
    val nodes: List<GraphNodeSpec> = listOf(
        GraphNodeSpec("request_analyzer", "Request Analyzer", "Analyzer", layer = 0, lane = 0.5f),
        GraphNodeSpec("task_planner", "Task Planner", "Planner", layer = 1, lane = 0.5f),
        GraphNodeSpec("supervisor", "Supervisor Router", "Supervisor", layer = 2, lane = 0.5f),
        GraphNodeSpec("research_agent", "Research Agent (RAG)", "Research", layer = 3, lane = 0.12f, isConditionalBranch = true),
        GraphNodeSpec("document_agent", "Document Agent", "Documents", layer = 3, lane = 0.37f, isConditionalBranch = true),
        GraphNodeSpec("data_analysis_agent", "Data Analysis Agent", "Analytics", layer = 3, lane = 0.63f, isConditionalBranch = true),
        GraphNodeSpec("tool_execution_agent", "Action / Tool Agent", "Action", layer = 3, lane = 0.88f, isConditionalBranch = true),
        GraphNodeSpec("human_approval", "Human-in-the-Loop Gate", "Approval", layer = 4, lane = 0.80f, isConditionalBranch = true, isInterruptGate = true),
        GraphNodeSpec("quality_assurance", "Quality Assurance", "QA Check", layer = 4, lane = 0.32f),
        GraphNodeSpec("report_generator", "Report Generator", "Report", layer = 5, lane = 0.5f),
        GraphNodeSpec("error_handler", "Error & Retry Handler", "Recovery", layer = 5, lane = 0.88f, isConditionalBranch = true),
    )

    val edges: List<GraphEdgeSpec> = listOf(
        GraphEdgeSpec("request_analyzer", "task_planner"),
        GraphEdgeSpec("task_planner", "supervisor"),
        GraphEdgeSpec("supervisor", "research_agent", "RAG", isConditional = true),
        GraphEdgeSpec("supervisor", "document_agent", "Docs", isConditional = true),
        GraphEdgeSpec("supervisor", "data_analysis_agent", "Data", isConditional = true),
        GraphEdgeSpec("supervisor", "tool_execution_agent", "Tool", isConditional = true),
        GraphEdgeSpec("research_agent", "quality_assurance"),
        GraphEdgeSpec("document_agent", "quality_assurance"),
        GraphEdgeSpec("data_analysis_agent", "quality_assurance"),
        GraphEdgeSpec("tool_execution_agent", "human_approval", "Sensitive", isConditional = true),
        GraphEdgeSpec("tool_execution_agent", "quality_assurance", "Safe", isConditional = true),
        GraphEdgeSpec("human_approval", "quality_assurance", "Approved"),
        GraphEdgeSpec("quality_assurance", "report_generator"),
        GraphEdgeSpec("supervisor", "error_handler", "Retry/Fail", isConditional = true),
    )
}

data class RagChunk(
    val chunkId: String,
    val documentId: String,
    val documentName: String,
    val department: String,
    val accessLevel: String,
    val pageNumber: Int,
    val content: String,
)

data class RagSearchResult(
    val chunk: RagChunk,
    val keywordScore: Double,
    val semanticScore: Double,
    val rerankScore: Double,
)

enum class RetrievalConfidence(val label: String) {
    HIGH("High Grounding Confidence"),
    MEDIUM("Moderate Grounding Confidence"),
    LOW("Low Evidence Coverage"),
    INSUFFICIENT("Insufficient Knowledge Base Evidence"),
}

data class RagRetrievalResponse(
    val rewrittenQuery: String,
    val results: List<RagSearchResult>,
    val confidence: RetrievalConfidence,
    val latencyMs: Long,
)

data class ChartMetricBar(
    val label: String,
    val value: Double,
    val comparisonValue: Double? = null,
    val unit: String = "$",
)

data class ChartDataSeries(
    val title: String,
    val subtitle: String,
    val bars: List<ChartMetricBar>,
)

data class BusinessToolSpec(
    val name: String,
    val description: String,
    val inputSchemaSummary: String,
    val permissionRequired: String,
    val requiresHumanApproval: Boolean,
    val riskLevel: String,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
