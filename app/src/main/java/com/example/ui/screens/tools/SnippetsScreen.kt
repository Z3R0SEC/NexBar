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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.database.SnippetEntity
import com.example.ui.components.CopyIconButton
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusInfo

@Composable
fun SnippetsScreen(
    snippets: List<SnippetEntity>,
    activeWorkspaceId: Long,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSaveSnippet: (SnippetEntity) -> Unit,
    onDeleteSnippet: (SnippetEntity) -> Unit,
    onToggleSnippetFavorite: (SnippetEntity) -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var editingSnippet by remember { mutableStateOf<SnippetEntity?>(null) }

    val categories = remember(snippets) {
        snippets.map { it.category }.distinct().sorted()
    }

    val filtered = remember(snippets, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        snippets.filter { s ->
            val catOk = selectedCategory == null || s.category == selectedCategory
            val qOk = q.isEmpty() ||
                s.title.lowercase().contains(q) ||
                s.content.lowercase().contains(q) ||
                s.notes.lowercase().contains(q) ||
                s.category.lowercase().contains(q)
            catOk && qOk
        }
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Payload & Snippet Library",
                subtitle = "Templates, Notes & Training Lab Probes",
                isOfflineCapable = true,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSnippet = SnippetEntity(
                        title = "",
                        category = "Request Templates",
                        content = "",
                        notes = "",
                        workspaceId = activeWorkspaceId
                    )
                },
                modifier = Modifier.testTag("add_snippet_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Create snippet")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("snippets_screen")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoticeBanner(
                    title = "Safe Diagnostic & Training Templates",
                    message = "Built-in samples are manual copy-only templates for authorized local training labs and API diagnostics. Nothing executes automatically.",
                    accentColor = StatusInfo
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search snippets and notes...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${snippets.size})") }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { snippet ->
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(snippet.title, style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(text = snippet.category, color = MaterialTheme.colorScheme.primary)
                                        if (snippet.isBuiltInTemplate) {
                                            StatusBadge(text = "SAMPLE TEMPLATE", color = StatusInfo)
                                        }
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { onToggleSnippetFavorite(snippet) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            if (snippet.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "Favorite snippet",
                                            tint = if (snippet.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    CopyIconButton(textToCopy = snippet.content, label = snippet.title)
                                    IconButton(
                                        onClick = { editingSnippet = snippet },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit snippet")
                                    }
                                    IconButton(
                                        onClick = { onDeleteSnippet(snippet) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete snippet")
                                    }
                                }
                            }
                            MonoCodeBox(text = snippet.content)
                            if (snippet.notes.isNotBlank()) {
                                Text(
                                    text = snippet.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item { MotadevFooter() }
            }
        }
    }

    editingSnippet?.let { current ->
        var title by remember(current) { mutableStateOf(current.title) }
        var category by remember(current) { mutableStateOf(current.category) }
        var content by remember(current) { mutableStateOf(current.content) }
        var notes by remember(current) { mutableStateOf(current.notes) }

        AlertDialog(
            onDismissRequest = { editingSnippet = null },
            title = { Text(if (current.id == 0L) "New Snippet" else "Edit Snippet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Snippet / Template Content") },
                        minLines = 3,
                        maxLines = 6,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Testing Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && content.isNotBlank()) {
                            onSaveSnippet(
                                current.copy(
                                    title = title.trim(),
                                    category = category.trim().ifBlank { "General" },
                                    content = content,
                                    notes = notes.trim(),
                                    isBuiltInTemplate = false
                                )
                            )
                            editingSnippet = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSnippet = null }) { Text("Cancel") }
            }
        )
    }
}
