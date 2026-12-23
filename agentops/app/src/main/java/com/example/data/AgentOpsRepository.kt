package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AgentLogRecord
import com.example.model.ApprovalRequest
import com.example.model.EvaluationRun
import com.example.model.KnowledgeDocument
import com.example.model.UserSettings
import com.example.model.WorkflowRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

class AgentOpsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        userId: String,
        collectionName: String,
        orderField: String = "createdAt",
        mapper: (List<DocumentSnapshot>) -> List<T>,
    ): Flow<List<T>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .orderBy(orderField, Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWorkflows(userId: String): Flow<List<WorkflowRecord>> =
        observeCollection(userId, "workflows") { docs ->
            docs.mapNotNull {
                it.toObject(WorkflowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeAgentLogs(userId: String): Flow<List<AgentLogRecord>> =
        observeCollection(userId, "agentLogs") { docs ->
            docs.mapNotNull {
                it.toObject(AgentLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeDocuments(userId: String): Flow<List<KnowledgeDocument>> =
        observeCollection(userId, "documents") { docs ->
            docs.mapNotNull {
                it.toObject(KnowledgeDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeApprovals(userId: String): Flow<List<ApprovalRequest>> =
        observeCollection(userId, "approvals") { docs ->
            docs.mapNotNull {
                it.toObject(ApprovalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeEvaluations(userId: String): Flow<List<EvaluationRun>> =
        observeCollection(userId, "evaluations") { docs ->
            docs.mapNotNull {
                it.toObject(EvaluationRun::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "users/$uid/settings/workspace"
        emitAll(
            userRoot(uid).collection("settings").document("workspace")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(id = "workspace", userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createWorkflow(workflow: WorkflowRecord): Result<String> {
        val workflowId = "wf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("workflows").document(workflowId)
            docPath = docRef.path
            val payload = workflow.copy(userId = uid).toCreateMap()
            docRef.set(payload).await()
            Result.success(workflowId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWorkflowCheckpoint(
        workflowId: String,
        title: String? = null,
        taskCategory: String? = null,
        status: String? = null,
        activeNode: String? = null,
        selectedAgents: List<String>? = null,
        completedNodes: List<String>? = null,
        failedNodes: List<String>? = null,
        planSummary: String? = null,
        executiveReport: String? = null,
        citations: List<String>? = null,
        chartJson: String? = null,
        errorMessage: String? = null,
        tokenCount: Long? = null,
        estimatedCostUsd: Double? = null,
        durationMs: Long? = null,
        qaVerified: Boolean? = null,
        qaScore: Long? = null,
        retryCount: Long? = null,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            require(workflowId.isNotBlank()) { "Workflow ID cannot be blank" }
            val docRef = userRoot(uid).collection("workflows").document(workflowId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.let { updates["title"] = it.take(200) }
            taskCategory?.let { updates["taskCategory"] = it.take(80) }
            status?.let { updates["status"] = it }
            activeNode?.let { updates["activeNode"] = it.take(60) }
            selectedAgents?.let { updates["selectedAgents"] = it.take(10) }
            completedNodes?.let { updates["completedNodes"] = it.take(15) }
            failedNodes?.let { updates["failedNodes"] = it.take(15) }
            planSummary?.let { updates["planSummary"] = it.take(4000) }
            executiveReport?.let { updates["executiveReport"] = it.take(20000) }
            citations?.let { updates["citations"] = it.take(25) }
            chartJson?.let { updates["chartJson"] = it.take(10000) }
            errorMessage?.let { updates["errorMessage"] = it.take(1500) }
            tokenCount?.let { updates["tokenCount"] = it.coerceAtLeast(0L) }
            estimatedCostUsd?.let { updates["estimatedCostUsd"] = it.coerceAtLeast(0.0) }
            durationMs?.let { updates["durationMs"] = it.coerceAtLeast(0L) }
            qaVerified?.let { updates["qaVerified"] = it }
            qaScore?.let { updates["qaScore"] = it.coerceIn(0L, 100L) }
            retryCount?.let { updates["retryCount"] = it.coerceIn(0L, 5L) }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logAgentStep(log: AgentLogRecord): Result<Unit> {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/agentLogs/$logId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("agentLogs").document(logId)
            docPath = docRef.path
            docRef.set(log.copy(userId = uid).toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ingestDocument(doc: KnowledgeDocument): Result<String> {
        val docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        var docPath = "users/unauthenticated/documents/$docId"
        return try {
            val uid = requireUserId()
            val existingDocs = userRoot(uid).collection("documents")
                .whereEqualTo("contentHash", doc.contentHash)
                .limit(1)
                .get()
                .await()
            if (!existingDocs.isEmpty) {
                val existingId = existingDocs.documents.first().id
                return Result.failure(IllegalStateException("Duplicate document detected (already indexed as $existingId)."))
            }
            val docRef = userRoot(uid).collection("documents").document(docId)
            docPath = docRef.path
            docRef.set(doc.copy(userId = uid).toCreateMap()).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reindexDocument(
        docId: String,
        keywords: List<String>,
        chunkCount: Long,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/documents/$docId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("documents").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "keywords" to keywords.take(30),
                    "chunkCount" to chunkCount.coerceIn(1L, 500L),
                    "status" to "INDEXED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(docId: String): Result<Unit> {
        var docPath = "users/unauthenticated/documents/$docId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("documents").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createApprovalRequest(request: ApprovalRequest): Result<String> {
        val approvalId = "apr_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        var docPath = "users/unauthenticated/approvals/$approvalId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("approvals").document(approvalId)
            docPath = docRef.path
            docRef.set(request.copy(userId = uid).toCreateMap()).await()
            Result.success(approvalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveApproval(
        approvalId: String,
        approved: Boolean,
        decisionNote: String,
        executionResult: String,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/approvals/$approvalId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("approvals").document(approvalId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to if (approved) "APPROVED" else "REJECTED",
                    "executed" to approved,
                    "decisionNote" to decisionNote.take(500),
                    "executionResult" to executionResult.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveEvaluationRun(run: EvaluationRun): Result<String> {
        val evalId = "eval_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        var docPath = "users/unauthenticated/evaluations/$evalId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("evaluations").document(evalId)
            docPath = docRef.path
            docRef.set(run.copy(userId = uid).toCreateMap()).await()
            Result.success(evalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserSettings(settings: UserSettings): Result<Unit> {
        var docPath = "users/unauthenticated/settings/workspace"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("settings").document("workspace")
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "preferredModel" to settings.preferredModel.take(80),
                        "chunkSize" to settings.chunkSize.coerceIn(100L, 2000L),
                        "chunkOverlap" to settings.chunkOverlap.coerceIn(0L, 500L),
                        "requireApprovalForEmail" to settings.requireApprovalForEmail,
                        "allowWebResearch" to settings.allowWebResearch,
                        "customInstructions" to settings.customInstructions.take(2000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(settings.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadDemoEnterpriseKnowledge(): Result<Int> {
        return try {
            val uid = requireUserId()
            val samples = listOf(
                KnowledgeDocument(
                    userId = uid,
                    title = "Q4_Enterprise_Sales_Report.csv",
                    fileType = "CSV",
                    department = "Sales & Revenue",
                    accessLevel = "INTERNAL",
                    contentText = """
                        Product,Region,Q3_Revenue,Q4_Revenue,Units_Sold,Margin_Pct
                        Nexus AI Orchestrator,North America,420000,595000,340,78.5
                        VectorVault RAG Enterprise,EMEA,285000,412000,260,81.2
                        GuardRail Compliance Suite,North America,195000,278000,190,74.0
                        FlowSync Connectors,APAC,160000,142000,145,66.4
                        PulseOps Analytics,LATAM,98000,136000,118,71.8
                        EdgeStream Gateway,EMEA,112000,119000,95,69.5
                    """.trimIndent(),
                    keywords = listOf("sales", "q4", "q3", "revenue", "nexus", "vectorvault", "guardrail", "growth", "margin"),
                    chunkCount = 2L,
                    status = "INDEXED",
                    sizeBytes = 512L,
                ),
                KnowledgeDocument(
                    userId = uid,
                    title = "Sales_Manager_Communication_Policy.txt",
                    fileType = "TXT",
                    department = "Governance & Compliance",
                    accessLevel = "INTERNAL",
                    contentText = """
                        [Page 1] Enterprise Reporting & Sales Escalation Policy v2.4
                        1. Executive summaries for quarterly revenue reports must highlight top 3 revenue-generating SKUs, quarter-over-quarter percentage variance, and any product line experiencing negative growth (such as APAC FlowSync Connectors down -11.25%).
                        2. All external or manager-level email summaries addressed to Sarah Lin (VP of Sales, sarah.lin@enterprise.io) require Human-in-the-Loop approval before dispatch.
                        3. Reports must cite source filenames and section numbers accurately without fabricating metrics.
                        [Page 2] Compliance & Data Privacy Guardrails
                        All customer complaints tagged CRITICAL or SLA-BREACH must be routed within 4 hours to Tier-2 Escalation Engineering. SOC2 Type II audit logs require immutable timestamps and idempotency keys on every approved action.
                    """.trimIndent(),
                    keywords = listOf("policy", "compliance", "approval", "sales manager", "sarah lin", "soc2", "escalation"),
                    chunkCount = 2L,
                    status = "INDEXED",
                    sizeBytes = 790L,
                ),
                KnowledgeDocument(
                    userId = uid,
                    title = "Customer_Complaints_Triage_Log.csv",
                    fileType = "CSV",
                    department = "Customer Success",
                    accessLevel = "CONFIDENTIAL",
                    contentText = """
                        Ticket_ID,Account,Severity,Category,Summary
                        TKT-901,Apex Bank,CRITICAL,Latency,P99 RAG retrieval exceeded 4.2s during morning batch ingestion
                        TKT-902,Nordic Retail,HIGH,Billing,Duplicate invoice INV-4412 flagged by AP department
                        TKT-903,Helios Logistics,MEDIUM,Connector,SFTP sync retry triggered twice overnight
                        TKT-904,Vanguard Health,CRITICAL,Access Control,SSO role mapping reset after directory sync
                        TKT-905,Kestrel Media,LOW,UI,Export CSV column order preference request
                    """.trimIndent(),
                    keywords = listOf("complaints", "urgency", "critical", "triage", "apex bank", "invoice", "latency"),
                    chunkCount = 2L,
                    status = "INDEXED",
                    sizeBytes = 540L,
                ),
            )
            var inserted = 0
            for (sample in samples) {
                val hashed = sample.copy(contentHash = sha256(sample.contentText))
                val res = ingestDocument(hashed)
                if (res.isSuccess) inserted++
            }
            Result.success(inserted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AgentOpsRepo", "Failed to load demo knowledge", e)
            Result.failure(e)
        }
    }

    companion object {
        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
