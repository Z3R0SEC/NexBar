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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.dns.DnsLookupEngine
import com.example.tools.dns.DnsLookupResult
import com.example.tools.dns.DnsRecordType
import com.example.tools.dns.DohProvider
import com.example.ui.components.CopyIconButton
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

@Composable
fun DnsLookupScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onRecordHistory: (host: String, summary: String, durationMs: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var domainInput by remember { mutableStateOf("example.com") }
    var selectedType by remember { mutableStateOf(DnsRecordType.A) }
    var selectedProvider by remember { mutableStateOf(DohProvider.CLOUDFLARE) }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<DnsLookupResult?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "DNS Lookup",
                subtitle = "Real DNS-over-HTTPS Resolver",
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
                .testTag("dns_lookup_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "External DoH Provider Notice",
                    message = "Queries are sent over HTTPS to ${selectedProvider.displayName}.",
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
                            value = domainInput,
                            onValueChange = { domainInput = it },
                            label = { Text("Domain Name") },
                            placeholder = { Text("example.com") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("dns_domain_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DnsRecordType.entries) { type ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = { selectedType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DohProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = selectedProvider == provider,
                                    onClick = { selectedProvider = provider },
                                    label = { Text(provider.name) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    val res = DnsLookupEngine.lookup(domainInput, selectedType, selectedProvider)
                                    result = res
                                    isLoading = false
                                    onRecordHistory(
                                        res.domain.ifBlank { domainInput },
                                        "${res.recordType.label}: ${res.records.size} record(s) (${res.statusLabel})",
                                        res.durationMs
                                    )
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().testTag("dns_lookup_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Querying DoH...")
                            } else {
                                Text("Run DNS Lookup")
                            }
                        }
                    }
                }
            }

            result?.let { res ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            text = res.statusLabel,
                            color = if (res.statusCode == 0 && res.errorMessage == null) StatusSuccess else StatusError
                        )
                        StatusBadge(text = "${res.durationMs} ms", color = StatusInfo)
                        StatusBadge(text = "${res.records.size} record(s)", color = MaterialTheme.colorScheme.primary)
                    }
                }

                if (res.errorMessage != null) {
                    item {
                        NoticeBanner(title = "DNS Lookup Result", message = res.errorMessage, accentColor = StatusError)
                    }
                } else if (res.records.isEmpty()) {
                    item {
                        Text(
                            "No ${res.recordType.label} records returned for ${res.domain}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(res.records) { rec ->
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(text = rec.typeLabel, color = MaterialTheme.colorScheme.primary)
                                    StatusBadge(text = "TTL ${rec.ttlSeconds}s", color = MaterialTheme.colorScheme.secondary)
                                }
                                Text(
                                    text = rec.data,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                Text(
                                    text = rec.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            CopyIconButton(textToCopy = rec.data, label = "${rec.typeLabel} Record")
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
