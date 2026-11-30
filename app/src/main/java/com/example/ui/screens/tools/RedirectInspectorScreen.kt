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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.redirects.RedirectInspectorEngine
import com.example.tools.redirects.RedirectTraceResult
import com.example.ui.components.HttpStatusBadge
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch

@Composable
fun RedirectInspectorScreen(
    defaultUserAgent: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onRecordHistory: (host: String, summary: String, durationMs: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("http://github.com") }
    var followRedirects by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var trace by remember { mutableStateOf<RedirectTraceResult?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Redirect Inspector",
                subtitle = "Hop-by-Hop HTTP Redirect Tracer",
                isOfflineCapable = false,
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
                .testTag("redirect_inspector_screen"),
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
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Starting URL") },
                            singleLine = true,
                            trailingIcon = { PasteButton(onPasted = { urlInput = it.trim() }) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("redirect_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Follow Redirects", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Disable to inspect only the first response hop",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = followRedirects, onCheckedChange = { followRedirects = it })
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    val res = RedirectInspectorEngine.inspect(urlInput, followRedirects, defaultUserAgent)
                                    trace = res
                                    isLoading = false
                                    onRecordHistory(
                                        res.initialUrl,
                                        "${res.redirectCount} redirect(s) -> ${res.finalUrl}",
                                        res.totalDurationMs
                                    )
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().testTag("redirect_trace_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Tracing Redirects...")
                            } else {
                                Text("Trace Redirect Chain")
                            }
                        }
                    }
                }
            }

            trace?.let { res ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(text = "${res.redirectCount} Redirect(s)", color = MaterialTheme.colorScheme.primary)
                        StatusBadge(text = "${res.hops.size} Hop(s)", color = MaterialTheme.colorScheme.secondary)
                        StatusBadge(text = "${res.totalDurationMs} ms", color = StatusInfo)
                    }
                }

                if (res.loopDetected || res.excessiveRedirects || res.errorMessage != null) {
                    item {
                        NoticeBanner(
                            title = when {
                                res.loopDetected -> "Redirect Loop Detected"
                                res.excessiveRedirects -> "Excessive Redirects"
                                else -> "Trace Notice"
                            },
                            message = res.errorMessage ?: "Redirect trace stopped.",
                            accentColor = StatusError
                        )
                    }
                }

                item {
                    MonoCodeBox(text = res.finalUrl, title = "Final Destination")
                }

                items(res.hops, key = { it.step }) { hop ->
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(text = "HOP ${hop.step}", color = MaterialTheme.colorScheme.primary)
                                    HttpStatusBadge(statusCode = hop.statusCode)
                                    Text(hop.statusMessage, style = MaterialTheme.typography.labelLarge)
                                }
                                StatusBadge(text = "${hop.durationMs} ms", color = StatusInfo)
                            }
                            Text(
                                text = hop.requestUrl,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            if (!hop.locationHeader.isNullOrBlank()) {
                                Text(
                                    text = "Location -> ${hop.resolvedNextUrl ?: hop.locationHeader}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (hop.protocolDowngrade) {
                                NoticeBanner(
                                    title = "HTTPS -> HTTP Downgrade",
                                    message = "Redirect target downgraded from HTTPS to unencrypted HTTP.",
                                    accentColor = StatusWarning
                                )
                            }
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
