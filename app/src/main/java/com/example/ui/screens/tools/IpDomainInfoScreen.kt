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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.ip.DomainResolutionSummary
import com.example.tools.ip.ExternalIpMetadata
import com.example.tools.ip.IpClassification
import com.example.tools.ip.IpDomainInfoEngine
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
fun IpDomainInfoScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var targetInput by remember { mutableStateOf("1.1.1.1") }
    var isLoading by remember { mutableStateOf(false) }
    var ipInfo by remember { mutableStateOf<IpClassification?>(null) }
    var domainSummary by remember { mutableStateOf<DomainResolutionSummary?>(null) }
    var externalMeta by remember { mutableStateOf<ExternalIpMetadata?>(null) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "IP & Domain Info",
                subtitle = "Address Classification, DNS & Attributed ASN Lookup",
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
                .testTag("ip_domain_info_screen"),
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
                            value = targetInput,
                            onValueChange = { targetInput = it },
                            label = { Text("IPv4 / IPv6 Address or Domain") },
                            placeholder = { Text("1.1.1.1 or example.com") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("ip_domain_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoading = true
                                        externalMeta = null
                                        if (IpDomainInfoEngine.isIpLiteral(targetInput)) {
                                            ipInfo = IpDomainInfoEngine.classifyIp(targetInput)
                                            domainSummary = null
                                        } else {
                                            ipInfo = null
                                            domainSummary = IpDomainInfoEngine.resolveDomainSummary(targetInput)
                                        }
                                        isLoading = false
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f).testTag("ip_analyze_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Analyzing...")
                                } else {
                                    Text("Inspect Local / DNS")
                                }
                            }
                        }
                    }
                }
            }

            ipInfo?.let { info ->
                item {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Local IP Classification")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(text = info.version, color = MaterialTheme.colorScheme.primary)
                                StatusBadge(
                                    text = if (info.isPublicRoutable) "Public Routable" else "Private / Reserved",
                                    color = if (info.isPublicRoutable) StatusSuccess else StatusWarning
                                )
                            }
                            Text("Address: ${info.ipAddress}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            Text("Scope: ${info.scope}", style = MaterialTheme.typography.bodySmall)
                            Text("Details: ${info.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            if (info.isValid && info.isPublicRoutable) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isLoading = true
                                            externalMeta = IpDomainInfoEngine.fetchExternalIpMetadata(info.ipAddress)
                                            isLoading = false
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Query External ASN / Region (ipwho.is)")
                                }
                            }
                        }
                    }
                }
            }

            domainSummary?.let { dom ->
                if (dom.errorMessage != null) {
                    item {
                        NoticeBanner(title = "Domain Lookup Error", message = dom.errorMessage, accentColor = StatusError)
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Domain Resolution: ${dom.hostname}")
                            if (dom.resolvedIps.isNotEmpty()) {
                                dom.resolvedIps.forEach { ip ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusBadge(text = ip.version, color = MaterialTheme.colorScheme.primary)
                                        Text(ip.ipAddress, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                        Text("(${ip.scope})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                val firstPublic = dom.resolvedIps.firstOrNull { it.isPublicRoutable }
                                if (firstPublic != null) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isLoading = true
                                                externalMeta = IpDomainInfoEngine.fetchExternalIpMetadata(firstPublic.ipAddress)
                                                isLoading = false
                                            }
                                        },
                                        enabled = !isLoading,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Lookup ASN / Region for ${firstPublic.ipAddress} (ipwho.is)")
                                    }
                                }
                            }
                            if (dom.aRecords.isNotEmpty()) Text("A: ${dom.aRecords.joinToString(", ")}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            if (dom.aaaaRecords.isNotEmpty()) Text("AAAA: ${dom.aaaaRecords.joinToString(", ")}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            if (dom.nsRecords.isNotEmpty()) Text("NS: ${dom.nsRecords.joinToString(", ")}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            if (dom.mxRecords.isNotEmpty()) Text("MX: ${dom.mxRecords.joinToString(", ")}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                    }
                }
            }

            externalMeta?.let { ext ->
                item {
                    if (ext.errorMessage != null) {
                        NoticeBanner(title = ext.providerName, message = ext.errorMessage, accentColor = StatusWarning)
                    } else {
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(text = "External Source: ${ext.providerName}", color = StatusInfo)
                                ext.asn?.let { Text("ASN: $it", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)) }
                                ext.organization?.let { Text("Network / Org: $it", style = MaterialTheme.typography.bodySmall) }
                                val loc = listOfNotNull(ext.city, ext.region, ext.country).joinToString(", ")
                                if (loc.isNotBlank()) Text("Approximate Region: $loc", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
