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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Send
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.curl.CurlParseResult
import com.example.tools.curl.CurlParserEngine
import com.example.tools.http.HttpRequestConfig
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.SectionTitle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning

@Composable
fun CurlImporterScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onImportToHttpLab: (HttpRequestConfig) -> Unit
) {
    var curlInput by remember {
        mutableStateOf(
            "curl -X POST https://httpbin.org/post \\\n  -H \"Content-Type: application/json\" \\\n  -H \"Accept: application/json\" \\\n  -d '{\"client\":\"NEXBAR\"}'"
        )
    }
    var parseResult by remember { mutableStateOf<CurlParseResult?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "cURL Importer",
                subtitle = "Safely parse cURL commands into HTTP Lab",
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
                .testTag("curl_importer_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "Input Parser Only",
                    message = "NEXBAR parses cURL flags in Kotlin without executing any shell command.",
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
                            value = curlInput,
                            onValueChange = { curlInput = it },
                            label = { Text("cURL Command") },
                            minLines = 4,
                            maxLines = 10,
                            trailingIcon = { PasteButton(onPasted = { curlInput = it }) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("curl_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { parseResult = CurlParserEngine.parse(curlInput) },
                                modifier = Modifier.weight(1f).testTag("curl_parse_button")
                            ) {
                                Text("Parse cURL")
                            }
                            OutlinedButton(
                                onClick = { curlInput = ""; parseResult = null }
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            parseResult?.let { res ->
                if (res.errorMessage != null) {
                    item {
                        NoticeBanner(title = "Parse Error", message = res.errorMessage, accentColor = StatusError)
                    }
                } else {
                    if (res.warnings.isNotEmpty()) {
                        item {
                            NoticeBanner(
                                title = "Parser Notices (${res.warnings.size})",
                                message = res.warnings.joinToString("\n• ", prefix = "• "),
                                accentColor = StatusWarning
                            )
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionTitle("Parsed Request Preview")
                                Text("Method: ${res.config.method.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text("URL: ${res.config.url}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                Text("Follow Redirects: ${res.config.followRedirects}", style = MaterialTheme.typography.bodySmall)
                                Text("Headers (${res.config.headers.size}):", style = MaterialTheme.typography.labelMedium)
                                if (res.config.headers.isNotEmpty()) {
                                    MonoCodeBox(
                                        text = res.config.headers.joinToString("\n") { "${it.key}: ${it.value}" }
                                    )
                                }
                                if (res.config.bodyContent.isNotEmpty()) {
                                    MonoCodeBox(
                                        text = res.config.bodyContent,
                                        title = "Body (${res.config.bodyType.label})"
                                    )
                                }

                                Button(
                                    onClick = { onImportToHttpLab(res.config) },
                                    modifier = Modifier.fillMaxWidth().testTag("curl_send_to_http_lab_button")
                                ) {
                                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Load into HTTP Lab")
                                }
                            }
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
