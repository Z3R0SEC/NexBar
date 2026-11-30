package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.tools.jwt.JwtInspectionResult
import com.example.tools.jwt.JwtInspectorEngine
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun JwtInspectorScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    var inspection by remember { mutableStateOf<JwtInspectionResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun decodeToken(raw: String) {
        JwtInspectorEngine.inspect(raw).fold(
            onSuccess = {
                inspection = it
                errorMsg = null
            },
            onFailure = {
                inspection = null
                errorMsg = it.message
            }
        )
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "JWT Inspector",
                subtitle = "Local Base64URL Header & Claim Decoder",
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
                .testTag("jwt_inspector_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "Verification Notice",
                    message = JwtInspectionResult.WARNING_UNVERIFIED + " A syntactically valid JWT does not prove authenticity without cryptographic key verification.",
                    accentColor = StatusWarning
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
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("JWT Token (eyJ...)") },
                            minLines = 3,
                            maxLines = 6,
                            trailingIcon = {
                                PasteButton(onPasted = {
                                    tokenInput = it
                                    decodeToken(it)
                                })
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("jwt_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { decodeToken(tokenInput) },
                                modifier = Modifier.weight(1f).testTag("jwt_decode_button")
                            ) {
                                Text("Decode JWT")
                            }
                            OutlinedButton(
                                onClick = {
                                    tokenInput = ""
                                    inspection = null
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
                    NoticeBanner(title = "Decode Error", message = errorMsg!!, accentColor = StatusError)
                }
            }

            inspection?.let { res ->
                item {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionTitle("Token Metadata")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(text = "alg: ${res.algorithm}", color = MaterialTheme.colorScheme.primary)
                                if (res.isExpiredByClock != null) {
                                    StatusBadge(
                                        text = if (res.isExpiredByClock) "EXPIRED (BY CLOCK)" else "WITHIN EXP WINDOW",
                                        color = if (res.isExpiredByClock) StatusError else StatusSuccess
                                    )
                                }
                            }
                            JwtMetaLine("Issuer (iss)", res.issuer)
                            JwtMetaLine("Subject (sub)", res.subject)
                            JwtMetaLine("Audience (aud)", res.audience)
                            JwtMetaLine("Issued At (iat)", res.issuedAtReadable)
                            JwtMetaLine("Not Before (nbf)", res.notBeforeReadable)
                            JwtMetaLine("Expires (exp)", res.expirationReadable)
                        }
                    }
                }

                item {
                    MonoCodeBox(text = res.headerJson, title = "Decoded Header", highlightJson = true)
                }

                item {
                    MonoCodeBox(text = res.payloadJson, title = "Decoded Payload", highlightJson = true)
                }

                if (res.claims.isNotEmpty()) {
                    item { SectionTitle("Claims Breakdown") }
                    items(res.claims) { claim ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(claim.key, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(claim.value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                if (claim.humanReadable != null) {
                                    Text(
                                        text = "Local time: ${claim.humanReadable}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = if (res.signaturePresent) "Signature segment present (${res.signatureSegment.length} chars) — not verified." else "No signature segment present (unsecured JWT).",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }

            item { MotadevFooter() }
        }
    }
}

@Composable
private fun JwtMetaLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
    }
}
