package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentOpsRepository
import com.example.engine.AgentOrchestrator
import com.example.engine.DataAnalysisEngine
import com.example.engine.EvaluationEngine
import com.example.engine.OrchestrationProgress
import com.example.engine.RagEngine
import com.example.engine.ToolRegistry
import com.example.model.AgentLogRecord
import com.example.model.ApprovalRequest
import com.example.model.ChartDataSeries
import com.example.model.EvaluationRun
import com.example.model.KnowledgeDocument
import com.example.model.RagRetrievalResponse
import com.example.model.UiState
import com.example.model.UserSettings
import com.example.model.WorkflowRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AgentOpsViewModel(
    private val repository: AgentOpsRepository,
    val currentUserId: String,
) : ViewModel() {

    val ragEngine = RagEngine()
    val dataEngine = DataAnalysisEngine()
    val toolRegistry = ToolRegistry()
    private val orchestrator = AgentOrchestrator(repository, ragEngine, dataEngine, toolRegistry)
    private val evaluationEngine = EvaluationEngine(ragEngine)

    private fun <T> Flow<List<T>>.asUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to observe $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val workflowsState: StateFlow<UiState<List<WorkflowRecord>>> =
        repository.observeWorkflows(currentUserId).asUiState("workflows")

    val logsState: StateFlow<UiState<List<AgentLogRecord>>> =
        repository.observeAgentLogs(currentUserId).asUiState("agentLogs")

    val documentsState: StateFlow<UiState<List<KnowledgeDocument>>> =
        repository.observeDocuments(currentUserId).asUiState("documents")

    val approvalsState: StateFlow<UiState<List<ApprovalRequest>>> =
        repository.observeApprovals(currentUserId).asUiState("approvals")

    val evaluationsState: StateFlow<UiState<List<EvaluationRun>>> =
        repository.observeEvaluations(currentUserId).asUiState("evaluations")

    val settingsState: StateFlow<UserSettings> =
        repository.observeSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing settings", error)
                emit(UserSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UserSettings(userId = currentUserId),
            )

    private val _selectedWorkflowId = MutableStateFlow<String?>(null)
    val selectedWorkflowId: StateFlow<String?> = _selectedWorkflowId.asStateFlow()

    private val _liveProgress = MutableStateFlow<OrchestrationProgress?>(null)
    val liveProgress: StateFlow<OrchestrationProgress?> = _liveProgress.asStateFlow()

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private val _ragSearchResult = MutableStateFlow<RagRetrievalResponse?>(null)
    val ragSearchResult: StateFlow<RagRetrievalResponse?> = _ragSearchResult.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearMessages() {
        _actionMessage.value = null
        _errorMessage.value = null
    }

    fun selectWorkflow(workflowId: String) {
        _selectedWorkflowId.value = workflowId
    }

    fun parseChart(chartJson: String): ChartDataSeries? = dataEngine.parseChart(chartJson)

    fun submitWorkflow(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) {
            _errorMessage.value = "Please enter an enterprise automation request."
            return
        }
        if (_isExecuting.value) return

        val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val currentSettings = settingsState.value

        viewModelScope.launch {
            _isExecuting.value = true
            _errorMessage.value = null
            _actionMessage.value = null
            _liveProgress.value = OrchestrationProgress("", "request_analyzer", "Initializing multi-agent workflow...")

            val result = orchestrator.runWorkflow(
                userId = currentUserId,
                userPrompt = trimmed,
                documents = docs,
                settings = currentSettings,
                onProgress = { progress ->
                    _selectedWorkflowId.value = progress.workflowId
                    _liveProgress.value = progress
                },
            )
            _isExecuting.value = false
            result.onSuccess { wfId ->
                _selectedWorkflowId.value = wfId
                _actionMessage.value = "Workflow checkpoint updated."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Workflow execution failed."
            }
        }
    }

    fun launchQuarterlySalesDemo(onNavigateToWorkspace: () -> Unit) {
        if (_isExecuting.value) return
        viewModelScope.launch {
            _isExecuting.value = true
            _errorMessage.value = null
            repository.loadDemoEnterpriseKnowledge()
            // Brief wait or pass demo docs directly if listener hasn't emitted yet
            val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
            val currentSettings = settingsState.value
            val demoPrompt =
                "Analyze the uploaded quarterly sales report, identify the top-performing products, " +
                    "compare sales with the previous quarter, prepare an executive summary and draft an email to the sales manager."
            onNavigateToWorkspace()

            val result = orchestrator.runWorkflow(
                userId = currentUserId,
                userPrompt = demoPrompt,
                documents = docs,
                settings = currentSettings,
                onProgress = { progress ->
                    _selectedWorkflowId.value = progress.workflowId
                    _liveProgress.value = progress
                },
            )
            _isExecuting.value = false
            result.onSuccess { wfId ->
                _selectedWorkflowId.value = wfId
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Demo workflow failed."
            }
        }
    }

    fun resolveApproval(
        approval: ApprovalRequest,
        approved: Boolean,
        decisionNote: String,
    ) {
        if (_isExecuting.value) return
        val workflows = (workflowsState.value as? UiState.Success)?.data.orEmpty()
        val workflow = workflows.find { it.id == approval.workflowId }

        viewModelScope.launch {
            _isExecuting.value = true
            _errorMessage.value = null
            if (workflow != null) {
                val res = orchestrator.resumeAfterApproval(
                    userId = currentUserId,
                    workflow = workflow,
                    approval = approval,
                    approved = approved,
                    decisionNote = decisionNote,
                    settings = settingsState.value,
                    onProgress = { progress ->
                        _selectedWorkflowId.value = progress.workflowId
                        _liveProgress.value = progress
                    },
                )
                res.onSuccess {
                    _actionMessage.value = if (approved) {
                        "Action approved and workflow resumed to completion."
                    } else {
                        "Action rejected. Workflow finalized without external execution."
                    }
                }.onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to resume workflow."
                }
            } else {
                val execResult = if (approved) {
                    toolRegistry.executeApprovedTool(
                        approval.toolName,
                        approval.targetRecipient,
                        approval.idempotencyKey,
                    ).statusMessage
                } else {
                    "Rejected by reviewer."
                }
                repository.resolveApproval(approval.id, approved, decisionNote, execResult)
                    .onSuccess { _actionMessage.value = "Approval decision recorded." }
                    .onFailure { _errorMessage.value = it.localizedMessage ?: "Approval update failed." }
            }
            _isExecuting.value = false
        }
    }

    fun ingestDocument(
        title: String,
        fileType: String,
        department: String,
        accessLevel: String,
        contentText: String,
    ) {
        val cleanTitle = title.trim()
        val cleanContent = contentText.trim()
        if (cleanTitle.isBlank() || cleanContent.isBlank()) {
            _errorMessage.value = "Document title and content are required."
            return
        }
        viewModelScope.launch {
            val settings = settingsState.value
            val keywords = ragEngine.extractKeywords(cleanContent)
            val tempDoc = KnowledgeDocument(
                userId = currentUserId,
                title = cleanTitle.take(200),
                fileType = fileType,
                department = department.ifBlank { "Operations" },
                accessLevel = accessLevel,
                contentHash = AgentOpsRepository.sha256(cleanContent),
                contentText = cleanContent.take(50000),
                keywords = keywords,
                status = "INDEXED",
                sizeBytes = cleanContent.toByteArray().size.toLong(),
            )
            val chunkCount = ragEngine.chunkDocument(
                tempDoc,
                settings.chunkSize.toInt(),
                settings.chunkOverlap.toInt(),
            ).size.coerceAtLeast(1).toLong()

            repository.ingestDocument(tempDoc.copy(chunkCount = chunkCount))
                .onSuccess { _actionMessage.value = "Indexed '$cleanTitle' ($chunkCount chunks)." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Document ingestion failed." }
        }
    }

    fun loadDemoEnterpriseDocs() {
        viewModelScope.launch {
            repository.loadDemoEnterpriseKnowledge()
                .onSuccess { count ->
                    _actionMessage.value = if (count > 0) {
                        "Loaded $count enterprise documents into Knowledge Base."
                    } else {
                        "Enterprise demo documents are already indexed."
                    }
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to load demo docs." }
        }
    }

    fun reindexDocument(doc: KnowledgeDocument) {
        viewModelScope.launch {
            val settings = settingsState.value
            val keywords = ragEngine.extractKeywords(doc.contentText)
            val chunkCount = ragEngine.chunkDocument(
                doc,
                settings.chunkSize.toInt(),
                settings.chunkOverlap.toInt(),
            ).size.coerceAtLeast(1).toLong()
            repository.reindexDocument(doc.id, keywords, chunkCount)
                .onSuccess { _actionMessage.value = "Re-indexed '${doc.title}' ($chunkCount chunks)." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Re-index failed." }
        }
    }

    fun deleteDocument(docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(docId)
                .onSuccess { _actionMessage.value = "Document removed from Knowledge Base." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun searchKnowledgeBase(query: String, departmentFilter: String, accessFilter: String) {
        val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val settings = settingsState.value
        _ragSearchResult.value = ragEngine.hybridSearch(
            query = query,
            documents = docs,
            chunkSize = settings.chunkSize.toInt(),
            chunkOverlap = settings.chunkOverlap.toInt(),
            departmentFilter = departmentFilter,
            accessFilter = accessFilter,
            topK = 6,
        )
    }

    fun runEvaluationSuite() {
        viewModelScope.launch {
            val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
            val workflows = (workflowsState.value as? UiState.Success)?.data.orEmpty()
            val settings = settingsState.value
            val run = evaluationEngine.runMeasuredEvaluation(
                userId = currentUserId,
                documents = docs,
                workflows = workflows,
                chunkSize = settings.chunkSize.toInt(),
                chunkOverlap = settings.chunkOverlap.toInt(),
            )
            repository.saveEvaluationRun(run)
                .onSuccess { _actionMessage.value = "Evaluation run saved (${run.passedCases}/${run.totalCases} passed)." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to save evaluation run." }
        }
    }

    fun saveSettings(settings: UserSettings) {
        viewModelScope.launch {
            repository.saveUserSettings(settings.copy(userId = currentUserId))
                .onSuccess { _actionMessage.value = "Workspace settings saved." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to save settings." }
        }
    }

    companion object {
        private const val TAG = "AgentOpsVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
