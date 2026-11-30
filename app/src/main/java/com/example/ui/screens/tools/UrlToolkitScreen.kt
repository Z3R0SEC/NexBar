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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.url.ParsedQueryParam
import com.example.tools.url.UrlToolkitEngine
import com.example.ui.components.CopyIconButton
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.SectionTitle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError

@Composable
fun UrlToolkitScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onSendToHttpLab: (String) -> Unit
) {
    val context = LocalContext.current
    var rawUrlInput by remember { mutableStateOf("https://api.example.com:8443/v2/search?q=nexbar%20tool&lang=en#results") }
    var scheme by remember { mutableStateOf("https") }
    var host by remember { mutableStateOf("api.example.com") }
    var port by remember { mutableStateOf("8443") }
    var effectivePortLabel by remember { mutableStateOf("8443") }
    var path by remember { mutableStateOf("/v2/search") }
    var fragment by remember { mutableStateOf("results") }
    var queryParams by remember {
        mutableStateOf(
            listOf(
                ParsedQueryParam(key = "q", value = "nexbar tool"),
                ParsedQueryParam(key = "lang", value = "en")
            )
        )
    }
    var rebuiltUrl by remember { mutableStateOf(rawUrlInput) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var encodeInput by remember { mutableStateOf("") }
    var encodeOutput by remember { mutableStateOf("") }

    fun runParse(target: String) {
        UrlToolkitEngine.parseUrl(target).fold(
            onSuccess = { parsed ->
                scheme = parsed.scheme
                host = parsed.host
                port = parsed.explicitPort
                effectivePortLabel = parsed.effectivePort?.toString() ?: "Default"
                path = parsed.path
                fragment = parsed.fragment
                queryParams = parsed.queryParams
                rebuiltUrl = parsed.rawUrl
                errorMsg = null
            },
            onFailure = { err ->
                errorMsg = err.message
            }
        )
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "URL Toolkit",
                subtitle = "Parser · Query Editor · Encoder",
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
                .testTag("url_toolkit_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = rawUrlInput,
                            onValueChange = { rawUrlInput = it },
                            label = { Text("URL to Parse") },
                            trailingIcon = {
                                PasteButton(onPasted = {
                                    rawUrlInput = it.trim()
                                    runParse(rawUrlInput)
                                })
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("url_toolkit_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { runParse(rawUrlInput) },
                                modifier = Modifier.weight(1f).testTag("url_parse_button")
                            ) {
                                Text("Parse URL")
                            }
                            OutlinedButton(
                                onClick = { rawUrlInput = ""; errorMsg = null }
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    NoticeBanner(title = "URL Parse Error", message = errorMsg!!, accentColor = StatusError)
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle("Extracted & Editable Components")
                        UrlComponentField("Scheme", scheme, { scheme = it })
                        UrlComponentField("Host", host, { host = it })
                        UrlComponentField("Port (Effective: $effectivePortLabel)", port, { port = it })
                        UrlComponentField("Path", path, { path = it })
                        UrlComponentField("Fragment (#)", fragment, { fragment = it })

                        SectionTitle("Query Parameters (${queryParams.size})")
                        queryParams.forEachIndexed { idx, param ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = param.key,
                                    onValueChange = { k ->
                                        queryParams = queryParams.toMutableList().apply { this[idx] = param.copy(key = k) }
                                    },
                                    placeholder = { Text("key") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = param.value,
                                    onValueChange = { v ->
                                        queryParams = queryParams.toMutableList().apply { this[idx] = param.copy(value = v) }
                                    },
                                    placeholder = { Text("value") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.weight(1.2f)
                                )
                                IconButton(
                                    onClick = { queryParams = queryParams.toMutableList().apply { removeAt(idx) } },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remove parameter")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { queryParams = queryParams + ParsedQueryParam(key = "", value = "") }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Param")
                            }
                            Button(
                                onClick = {
                                    UrlToolkitEngine.rebuildUrl(scheme, host, port, path, queryParams, fragment).fold(
                                        onSuccess = {
                                            rebuiltUrl = it
                                            errorMsg = null
                                        },
                                        onFailure = { errorMsg = it.message }
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("url_rebuild_button")
                            ) {
                                Icon(Icons.Outlined.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rebuild URL")
                            }
                        }

                        MonoCodeBox(text = rebuiltUrl, title = "Rebuilt URL")
                        OutlinedButton(
                            onClick = { onSendToHttpLab(rebuiltUrl) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Rebuilt URL in HTTP Lab")
                        }
                    }
                }
            }

            // Quick Component Encoder / Decoder
            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle("URL Component Encoder / Decoder")
                        OutlinedTextField(
                            value = encodeInput,
                            onValueChange = { encodeInput = it },
                            label = { Text("Component Text") },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { encodeOutput = UrlToolkitEngine.encodeComponent(encodeInput) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Encode") }
                            OutlinedButton(
                                onClick = { encodeOutput = UrlToolkitEngine.decodeComponent(encodeInput) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Decode") }
                        }
                        if (encodeOutput.isNotEmpty()) {
                            MonoCodeBox(text = encodeOutput, title = "Converted Component")
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}

@Composable
private fun UrlComponentField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier.weight(1f)
        )
        CopyIconButton(textToCopy = value, label = label)
    }
}
