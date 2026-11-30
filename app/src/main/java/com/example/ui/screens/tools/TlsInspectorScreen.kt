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
import com.example.tools.tls.TlsInspectionResult
import com.example.tools.tls.TlsInspectorEngine
import com.example.ui.components.CopyIconButton
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch

@Composable
fun TlsInspectorScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onRecordHistory: (host: String, summary: String, durationMs: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var hostInput by remember { mutableStateOf("example.com") }
    var portInput by remember { mutableStateOf("443") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TlsInspectionResult?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "TLS / SSL Inspector",
                subtitle = "Verified Certificate Chain & Handshake Probe",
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
                .testTag("tls_inspector_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "Strict TLS Verification",
                    message = "Connects directly to the host using standard Android TLS verification. Invalid or untrusted certificates are reported as failures rather than bypassed.",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hostInput,
                                onValueChange = { hostInput = it },
                                label = { Text("Hostname") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.weight(2f).testTag("tls_host_input")
                            )
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    val port = portInput.toIntOrNull() ?: 443
                                    val res = TlsInspectorEngine.inspect(hostInput, port)
                                    result = res
                                    isLoading = false
                                    onRecordHistory(
                                        res.hostname,
                                        "${res.connectionResult} (${res.tlsProtocol ?: "no TLS"}, ${res.certificates.size} cert(s))",
                                        res.durationMs
                                    )
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().testTag("tls_inspect_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Inspecting TLS...")
                            } else {
                                Text("Inspect Certificate")
                            }
                        }
                    }
                }
            }

            result?.let { res ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            text = res.connectionResult,
                            color = if (res.connected) StatusSuccess else StatusError
                        )
                        res.tlsProtocol?.let { StatusBadge(text = it, color = MaterialTheme.colorScheme.primary) }
                        StatusBadge(text = "${res.durationMs} ms", color = StatusInfo)
                    }
                }

                if (res.errorDetails != null) {
                    item {
                        NoticeBanner(title = res.connectionResult, message = res.errorDetails, accentColor = StatusError)
                    }
                }

                if (res.cipherSuite != null) {
                    item {
                        Text(
                            text = "Cipher Suite: ${res.cipherSuite}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (res.certificates.isNotEmpty()) {
                    item { SectionTitle("Certificate Chain (${res.certificates.size})") }
                    items(res.certificates, key = { it.position }) { cert ->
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
                                    StatusBadge(
                                        text = if (cert.position == 0) "Leaf Certificate" else "Intermediate #${cert.position}",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    val daysColor = when {
                                        cert.remainingDays < 0 -> StatusError
                                        cert.remainingDays < 30 -> StatusWarning
                                        else -> StatusSuccess
                                    }
                                    StatusBadge(text = "${cert.remainingDays} days left", color = daysColor)
                                }
                                TlsField("Subject", cert.subject)
                                TlsField("Issuer", cert.issuer)
                                TlsField("Valid From", cert.validFrom)
                                TlsField("Valid Until", cert.validUntil)
                                TlsField("Signature Alg", cert.signatureAlgorithm)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        TlsField("SHA-256 Fingerprint", cert.sha256Fingerprint)
                                    }
                                    CopyIconButton(textToCopy = cert.sha256Fingerprint, label = "SHA-256 Fingerprint")
                                }
                                if (cert.subjectAlternativeNames.isNotEmpty()) {
                                    TlsField(
                                        "Subject Alternative Names (${cert.subjectAlternativeNames.size})",
                                        cert.subjectAlternativeNames.joinToString("\n")
                                    )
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

@Composable
private fun TlsField(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
    }
}
