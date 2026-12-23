package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.signOut
import com.example.data.AgentOpsRepository
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_WORKSPACE = "workspace"
const val ROUTE_VISUALIZER = "visualizer"
const val ROUTE_KNOWLEDGE = "knowledge"
const val ROUTE_APPROVALS = "approvals"
const val ROUTE_GOVERNANCE = "governance"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val DESTINATIONS = listOf(
    NavDestination(ROUTE_DASHBOARD, "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(ROUTE_WORKSPACE, "Workspace", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavDestination(ROUTE_VISUALIZER, "Graph", Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    NavDestination(ROUTE_KNOWLEDGE, "RAG", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy),
    NavDestination(ROUTE_APPROVALS, "Approvals", Icons.Filled.Gavel, Icons.Outlined.Gavel),
    NavDestination(ROUTE_GOVERNANCE, "Console", Icons.Filled.Tune, Icons.Outlined.Tune),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    currentUserId: String,
    userEmail: String,
    onSignedOut: () -> Unit,
) {
    val viewModel: AgentOpsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AgentOpsViewModel(AgentOpsRepository(db), currentUserId)
            }
        }
    )

    val workflowsState by viewModel.workflowsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val approvalsState by viewModel.approvalsState.collectAsStateWithLifecycle()
    val evaluationsState by viewModel.evaluationsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedWorkflowId by viewModel.selectedWorkflowId.collectAsStateWithLifecycle()
    val liveProgress by viewModel.liveProgress.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecuting.collectAsStateWithLifecycle()
    val ragSearchResult by viewModel.ragSearchResult.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    val workflows = (workflowsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val approvals = (approvalsState as? UiState.Success)?.data.orEmpty()
    val pendingApprovalCount = approvals.count { it.status == "PENDING" }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(actionMessage, errorMessage) {
        val msg = errorMessage ?: actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        val title = when (currentRoute) {
                            ROUTE_DASHBOARD -> "AgentOps"
                            ROUTE_WORKSPACE -> "AI Workspace"
                            ROUTE_VISUALIZER -> "Workflow Visualizer"
                            ROUTE_KNOWLEDGE -> "Knowledge Base"
                            ROUTE_APPROVALS -> "Approval Center"
                            ROUTE_GOVERNANCE -> "Console & Settings"
                            else -> "AgentOps"
                        }
                        Text(title, style = MaterialTheme.typography.titleLarge)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                    if (dest.route == ROUTE_APPROVALS && pendingApprovalCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingApprovalCount.toString()) } }) {
                                            Icon(icon, contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWide) {
                    NavigationRail {
                        DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                    if (dest.route == ROUTE_APPROVALS && pendingApprovalCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingApprovalCount.toString()) } }) {
                                            Icon(icon, contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.route}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .widthIn(max = 920.dp)
                            .fillMaxSize(),
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                workflowsState = workflowsState,
                                approvalsState = approvalsState,
                                logsState = logsState,
                                isExecuting = isExecuting,
                                onRunSalesDemo = {
                                    viewModel.launchQuarterlySalesDemo {
                                        navigateTo(ROUTE_WORKSPACE)
                                    }
                                },
                                onOpenWorkspace = { navigateTo(ROUTE_WORKSPACE) },
                                onOpenApprovals = { navigateTo(ROUTE_APPROVALS) },
                                onInspectWorkflow = { wfId ->
                                    viewModel.selectWorkflow(wfId)
                                    navigateTo(ROUTE_WORKSPACE)
                                },
                            )
                        }
                        composable(ROUTE_WORKSPACE) {
                            WorkspaceScreen(
                                workflows = workflows,
                                logs = logs,
                                approvals = approvals,
                                selectedWorkflowId = selectedWorkflowId,
                                liveProgress = liveProgress,
                                isExecuting = isExecuting,
                                parseChart = viewModel::parseChart,
                                onSelectWorkflow = viewModel::selectWorkflow,
                                onSubmitPrompt = viewModel::submitWorkflow,
                                onResolveApproval = viewModel::resolveApproval,
                                onIngestFile = viewModel::ingestDocument,
                            )
                        }
                        composable(ROUTE_VISUALIZER) {
                            VisualizerScreen(
                                workflows = workflows,
                                logs = logs,
                                selectedWorkflowId = selectedWorkflowId,
                                onSelectWorkflow = viewModel::selectWorkflow,
                            )
                        }
                        composable(ROUTE_KNOWLEDGE) {
                            KnowledgeScreen(
                                documentsState = documentsState,
                                ragSearchResult = ragSearchResult,
                                onIngestDocument = viewModel::ingestDocument,
                                onLoadDemoDocs = viewModel::loadDemoEnterpriseDocs,
                                onReindexDocument = viewModel::reindexDocument,
                                onDeleteDocument = viewModel::deleteDocument,
                                onSearch = viewModel::searchKnowledgeBase,
                            )
                        }
                        composable(ROUTE_APPROVALS) {
                            ApprovalsScreen(
                                approvalsState = approvalsState,
                                isExecuting = isExecuting,
                                onResolveApproval = viewModel::resolveApproval,
                            )
                        }
                        composable(ROUTE_GOVERNANCE) {
                            GovernanceScreen(
                                workflows = workflows,
                                logs = logs,
                                evaluationsState = evaluationsState,
                                settings = settings,
                                toolRegistry = viewModel.toolRegistry,
                                userEmail = userEmail,
                                onRunEvaluation = viewModel::runEvaluationSuite,
                                onSaveSettings = viewModel::saveSettings,
                                onSignOut = {
                                    signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
