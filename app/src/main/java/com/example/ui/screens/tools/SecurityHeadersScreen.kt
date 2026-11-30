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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.headers.HeaderFindingLevel
import com.example.tools.headers.SecurityHeaderAnalyzerEngine
import com.example.tools.headers.SecurityHeadersOutcome
import com.example.tools.headers.SecurityHeadersReport
import com.example.ui.components.HttpStatusBadge
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch

@Composable
fun SecurityHeadersScreen(
    defaultUserAgent: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onRecordHistory: (host: String, summary: String, statusCode: Int?, durationMs: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("https://example.com") }
    var isLoading by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<SecurityHeadersReport?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Security Header Analyzer",
                subtitle = "Passive HTTP Response Header Audit",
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
                .testTag("security_headers_screen"),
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
                            label = { Text("Target URL") },
                            singleLine = true,
                            trailingIcon = { PasteButton(onPasted = { urlInput = it.trim() }) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("headers_url_input")
                        )

                        Button(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    errorMsg = null
                                    when (val outcome = SecurityHeaderAnalyzerEngine.analyzeUrl(urlInput, defaultUserAgent)) {
                                        is SecurityHeadersOutcome.Success -> {
                                            report = outcome.report
                                            val presentCount = outcome.report.checks.count { it.present }
                                            onRecordHistory(
                                                outcome.report.finalUrl,
                                                "$presentCount/${outcome.report.checks.size} security headers detected",
                                                outcome.report.statusCode,
                                                outcome.report.durationMs
                                            )
                                        }
                                        is SecurityHeadersOutcome.Failure -> {
                                            report = null
                                            errorMsg = "${outcome.title}: ${outcome.message}"
                                        }
                                    }
                                    isLoading = false
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().testTag("headers_analyze_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Fetching Headers...")
                            } else {
                                Text("Analyze Security Headers")
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    NoticeBanner(title = "Request Failed", message = errorMsg!!, accentColor = StatusError)
                }
            }

            report?.let { rep ->
                item {
                    val configured = rep.checks.count { it.present }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HttpStatusBadge(statusCode = rep.statusCode)
                        StatusBadge(text = "$configured/${rep.checks.size} Present", color = MaterialTheme.colorScheme.primary)
                        StatusBadge(text = "${rep.durationMs} ms", color = StatusInfo)
                    }
                }

                items(rep.checks, key = { it.headerName }) { check ->
                    val badgeColor = when (check.level) {
                        HeaderFindingLevel.CONFIGURED -> StatusSuccess
                        HeaderFindingLevel.ADVISORY -> StatusWarning
                        HeaderFindingLevel.RECOMMENDED -> StatusInfo
                        HeaderFindingLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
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
                                Text(
                                    text = check.headerName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(
                                        text = if (check.present) "DETECTED" else "MISSING",
                                        color = if (check.present) StatusSuccess else StatusWarning
                                    )
                                    StatusBadge(text = check.level.label, color = badgeColor)
                                }
                            }
                            if (check.value != null) {
                                Text(
                                    text = check.value,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Purpose: ${check.purpose}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Observation: ${check.observation}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Suggestion: ${check.suggestion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
