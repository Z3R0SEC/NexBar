package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.database.SavedRequestEntity
import com.example.database.SnippetEntity
import com.example.database.WorkspaceEntity
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.FormatUtils

@Composable
fun WorkspacesScreen(
    workspaces: List<WorkspaceEntity>,
    activeWorkspaceId: Long,
    savedRequests: List<SavedRequestEntity>,
    snippets: List<SnippetEntity>,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSelectWorkspace: (Long) -> Unit,
    onSaveWorkspace: (WorkspaceEntity) -> Unit,
    onDeleteWorkspace: (WorkspaceEntity) -> Unit,
    onLoadSavedRequest: (SavedRequestEntity) -> Unit,
    onDeleteSavedRequest: (SavedRequestEntity) -> Unit,
    onBack: () -> Unit
) {
    var editingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Workspaces",
                subtitle = "Authorized Scope, Notes, Findings & Saved Requests",
                isOfflineCapable = true,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingWorkspace = WorkspaceEntity(
                        name = "",
                        description = "",
                        authorizedDomain = "",
                        notes = "",
                        findings = ""
                    )
                },
                modifier = Modifier.testTag("add_workspace_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Create workspace")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("workspaces_screen"),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 80.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(workspaces, key = { it.id }) { ws ->
                val isActive = ws.id == activeWorkspaceId
                val wsRequests = savedRequests.filter { it.workspaceId == ws.id }
                val wsSnippetsCount = snippets.count { it.workspaceId == ws.id }

                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(ws.name, style = MaterialTheme.typography.titleMedium)
                                    if (isActive) {
                                        StatusBadge(text = "ACTIVE", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(
                                    text = "Created ${FormatUtils.formatTimestamp(ws.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                if (!isActive) {
                                    IconButton(
                                        onClick = { onSelectWorkspace(ws.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Switch to workspace",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { editingWorkspace = ws },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit workspace")
                                }
                                if (workspaces.size > 1) {
                                    IconButton(
                                        onClick = { onDeleteWorkspace(ws) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete workspace")
                                    }
                                }
                            }
                        }

                        if (ws.authorizedDomain.isNotBlank()) {
                            Text(
                                text = "Authorized Domain: ${ws.authorizedDomain}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (ws.description.isNotBlank()) {
                            Text(ws.description, style = MaterialTheme.typography.bodySmall)
                        }
                        if (ws.notes.isNotBlank()) {
                            Text(
                                text = "Notes: ${ws.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (ws.findings.isNotBlank()) {
                            Text(
                                text = "Findings: ${ws.findings}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusBadge(text = "${wsRequests.size} Saved Request(s)", color = MaterialTheme.colorScheme.primary)
                            StatusBadge(text = "$wsSnippetsCount Custom Snippet(s)", color = MaterialTheme.colorScheme.secondary)
                        }

                        if (wsRequests.isNotEmpty()) {
                            SectionTitle("Saved Requests")
                            wsRequests.forEach { req ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.name, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "${req.method} ${req.url}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        OutlinedButton(onClick = { onLoadSavedRequest(req) }) {
                                            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open")
                                        }
                                        IconButton(onClick = { onDeleteSavedRequest(req) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved request")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }

    editingWorkspace?.let { current ->
        var name by remember(current) { mutableStateOf(current.name) }
        var description by remember(current) { mutableStateOf(current.description) }
        var domain by remember(current) { mutableStateOf(current.authorizedDomain) }
        var notes by remember(current) { mutableStateOf(current.notes) }
        var findings by remember(current) { mutableStateOf(current.findings) }

        AlertDialog(
            onDismissRequest = { editingWorkspace = null },
            title = { Text(if (current.id == 0L) "Create Workspace" else "Edit Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Workspace Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it },
                        label = { Text("Authorized Target Domain") },
                        placeholder = { Text("staging.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = findings,
                        onValueChange = { findings = it },
                        label = { Text("Findings Summary") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveWorkspace(
                                current.copy(
                                    name = name.trim(),
                                    description = description.trim(),
                                    authorizedDomain = domain.trim(),
                                    notes = notes.trim(),
                                    findings = findings.trim()
                                )
                            )
                            editingWorkspace = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingWorkspace = null }) { Text("Cancel") }
            }
        )
    }
}
