package com.example.ui.screens.tools

import android.widget.Toast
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
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.encoding.EncodingEngine
import com.example.tools.encoding.EncodingOperation
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.utils.ClipboardUtils

@Composable
fun EncodingLabScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedOp by remember { mutableStateOf(EncodingOperation.BASE64_ENCODE) }
    var inputText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var liveMode by remember { mutableStateOf(true) }

    fun executeConversion() {
        EncodingEngine.transform(selectedOp, inputText).fold(
            onSuccess = {
                outputText = it
                errorMsg = null
            },
            onFailure = {
                outputText = ""
                errorMsg = it.message ?: "Conversion failed"
            }
        )
    }

    LaunchedEffect(inputText, selectedOp, liveMode) {
        if (liveMode) executeConversion()
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Encoding Lab",
                subtitle = "Local Base64, URL, HTML, Unicode, Hex, Binary, ASCII",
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
                .testTag("encoding_lab_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EncodingOperation.entries) { op ->
                        FilterChip(
                            selected = selectedOp == op,
                            onClick = { selectedOp = op },
                            label = { Text(op.label) }
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Operation: ${selectedOp.label}", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Live", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = liveMode, onCheckedChange = { liveMode = it })
                            }
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("Input") },
                            minLines = 4,
                            maxLines = 8,
                            trailingIcon = { PasteButton(onPasted = { inputText = it }) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("encoding_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { executeConversion() },
                                modifier = Modifier.weight(1f).testTag("encoding_convert_button")
                            ) {
                                Text("Convert")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (outputText.isNotEmpty() || errorMsg == null) {
                                        inputText = outputText
                                        selectedOp = EncodingEngine.oppositeOperation(selectedOp)
                                        executeConversion()
                                    }
                                },
                                modifier = Modifier.testTag("encoding_swap_button")
                            ) {
                                Icon(Icons.Outlined.SwapVert, contentDescription = "Swap input and output", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Swap")
                            }
                            OutlinedButton(
                                onClick = {
                                    inputText = ""
                                    outputText = ""
                                    errorMsg = null
                                }
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    NoticeBanner(title = "Invalid Input", message = errorMsg!!, accentColor = StatusError)
                }
            }

            item {
                MonoCodeBox(
                    text = outputText.ifEmpty { "(Output appears here)" },
                    title = "Output (${selectedOp.label})"
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(
                    onClick = {
                        ClipboardUtils.copyText(context, selectedOp.label, outputText)
                        Toast.makeText(context, "Output copied", Toast.LENGTH_SHORT).show()
                    },
                    enabled = outputText.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy Output")
                }
            }

            item { MotadevFooter() }
        }
    }
}
