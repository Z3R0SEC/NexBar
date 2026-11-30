package com.example.ui.screens.tools

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.hash.HashDigestResult
import com.example.tools.hash.HashingEngine
import com.example.ui.components.CopyIconButton
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HashingLabScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var fileLabel by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<HashDigestResult>>(HashingEngine.hashText("")) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val name = withContext(Dispatchers.IO) {
                        var display = uri.lastPathSegment ?: "Selected file"
                        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx != -1 && c.moveToFirst()) {
                                display = c.getString(idx)
                            }
                        }
                        display
                    }
                    val computed = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            HashingEngine.hashStream(stream)
                        } ?: throw IllegalStateException("Could not open file stream.")
                    }
                    fileLabel = name
                    results = computed
                    errorMsg = null
                } catch (e: Exception) {
                    errorMsg = e.message ?: "Failed to hash file."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Hashing Lab",
                subtitle = "MD5 · SHA-1 · SHA-256 · SHA-384 · SHA-512",
                isOfflineCapable = true,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("hashing_lab_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "One-Way Cryptographic Hashing",
                    message = "Cryptographic digests are deterministic one-way summaries of input bytes—they are not encryption and cannot be decrypted back into plaintext.",
                    accentColor = StatusInfo
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { text ->
                                inputText = text
                                fileLabel = null
                                results = HashingEngine.hashText(text)
                            },
                            label = { Text("Text Input (UTF-8)") },
                            minLines = 3,
                            maxLines = 7,
                            trailingIcon = {
                                PasteButton(onPasted = { pasted ->
                                    inputText = pasted
                                    fileLabel = null
                                    results = HashingEngine.hashText(pasted)
                                })
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("hashing_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    fileLabel = null
                                    results = HashingEngine.hashText(inputText)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Hash Text")
                            }
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("text/*", "application/*", "*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Load File")
                            }
                        }

                        if (fileLabel != null) {
                            Text(
                                text = "Showing digests for local file: $fileLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    NoticeBanner(title = "File Hash Error", message = errorMsg!!, accentColor = StatusError)
                }
            }

            items(results, key = { it.algorithm.name }) { digest ->
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(digest.algorithm.displayName, style = MaterialTheme.typography.titleSmall)
                                StatusBadge(text = "${digest.algorithm.bitLength}-bit", color = MaterialTheme.colorScheme.primary)
                            }
                            CopyIconButton(textToCopy = digest.hexLower, label = digest.algorithm.displayName)
                        }
                        Text(
                            text = digest.hexLower,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                        Text(
                            text = "Base64: ${digest.base64}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
