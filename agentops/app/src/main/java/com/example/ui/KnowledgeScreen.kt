package com.example.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Dataset
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.KnowledgeDocument
import com.example.model.RagRetrievalResponse
import com.example.model.UiState
import com.example.ui.theme.MonoCodeStyle

@Composable
fun KnowledgeScreen(
    documentsState: UiState<List<KnowledgeDocument>>,
    ragSearchResult: RagRetrievalResponse?,
    onIngestDocument: (String, String, String, String, String) -> Unit,
    onLoadDemoDocs: () -> Unit,
    onReindexDocument: (KnowledgeDocument) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onSearch: (String, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val documents = (documentsState as? UiState.Success)?.data.orEmpty()
    var searchQuery by remember { mutableStateOf("") }
    var deptFilter by remember { mutableStateOf("All") }
    var accessFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var displayName = "enterprise_doc.txt"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (content.isNotBlank()) {
                    val ext = displayName.substringAfterLast('.', "TXT").uppercase()
                    val fileType = if (ext in setOf("PDF", "DOCX", "TXT", "CSV", "XLSX", "JSON")) ext else "TXT"
                    onIngestDocument(displayName, fileType, "Operations", "INTERNAL", content)
                }
            }
        }
    }

    val departments = remember(documents) {
        listOf("All") + documents.map { it.department }.distinct()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enterprise Knowledge Base (RAG)", style = MaterialTheme.typography.headlineSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { filePicker.launch(arrayOf("text/*", "application/json", "text/csv")) },
                        modifier = Modifier.testTag("upload_doc_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "Upload document", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload File")
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("paste_doc_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add text document", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Doc")
                    }
                    OutlinedButton(
                        onClick = onLoadDemoDocs,
                        modifier = Modifier.testTag("load_demo_docs_button"),
                    ) {
                        Icon(Icons.Outlined.Dataset, contentDescription = "Load sample dataset", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Demo Docs")
                    }
                }
            }
        }

        // Hybrid RAG Search Panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Hybrid Search & Reranking", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Query chunks (e.g., Q4 revenue growth or Sarah Lin approval policy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rag_search_input"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    departments.forEach { dept ->
                        FilterChip(
                            selected = deptFilter == dept,
                            onClick = { deptFilter = dept },
                            label = { Text(dept, maxLines = 1) },
                        )
                    }
                    listOf("All", "INTERNAL", "CONFIDENTIAL").forEach { acc ->
                        if (acc != "All") {
                            FilterChip(
                                selected = accessFilter == acc,
                                onClick = { accessFilter = if (accessFilter == acc) "All" else acc },
                                label = { Text(acc, maxLines = 1) },
                            )
                        }
                    }
                }
                Button(
                    onClick = { onSearch(searchQuery, deptFilter, accessFilter) },
                    enabled = searchQuery.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("rag_search_button"),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search knowledge base", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Run Hybrid Retrieval")
                }

                if (ragSearchResult != null) {
                    Text(
                        text = "${ragSearchResult.confidence.label} • ${ragSearchResult.results.size} chunks (${ragSearchResult.latencyMs}ms)",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (ragSearchResult.results.isEmpty()) {
                        Text(
                            text = "Insufficient evidence in Knowledge Base for this query.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        ragSearchResult.results.forEach { hit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${hit.chunk.documentName} • p.${hit.chunk.pageNumber} • ${hit.chunk.chunkId} • Score ${String.format("%.2f", hit.rerankScore)}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = hit.chunk.content.take(260),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Indexed Documents (${documents.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(documents, key = { it.id }) { doc ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${doc.fileType} • ${doc.department} • ${doc.accessLevel} • ${doc.chunkCount} chunks",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onReindexDocument(doc) }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Re-index ${doc.title}")
                }
                IconButton(onClick = { onDeleteDocument(doc.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${doc.title}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var dept by remember { mutableStateOf("Operations") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Index Enterprise Document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Filename / Title") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = dept,
                        onValueChange = { dept = it },
                        label = { Text("Department") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Document Text or CSV") },
                        minLines = 4,
                        maxLines = 7,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fileType = if (title.endsWith(".csv", true)) "CSV" else "TXT"
                        onIngestDocument(title, fileType, dept, "INTERNAL", body)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank() && body.isNotBlank(),
                ) {
                    Text("Index")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
