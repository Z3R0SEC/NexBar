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
import com.example.tools.cookies.CookieInspectorEngine
import com.example.tools.cookies.ParsedCookie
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

@Composable
fun CookieInspectorScreen(
    initialCookieText: String,
    lastResponseCookies: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    var cookieInput by remember(initialCookieText) {
        mutableStateOf(
            initialCookieText.ifBlank {
                "Set-Cookie: session_id=demo_token; Path=/; HttpOnly; SameSite=Lax"
            }
        )
    }
    var parsedCookies by remember(cookieInput) {
        mutableStateOf(CookieInspectorEngine.parseCookies(cookieInput))
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Cookie Inspector",
                subtitle = "Attribute & Security Flag Analyzer",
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
                .testTag("cookie_inspector_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoticeBanner(
                    title = "Local Analysis Only",
                    message = "Cookie values are parsed strictly in memory and are never written to logs, analytics, or crash reports.",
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
                            value = cookieInput,
                            onValueChange = {
                                cookieInput = it
                                parsedCookies = CookieInspectorEngine.parseCookies(it)
                            },
                            label = { Text("Set-Cookie or Cookie Header(s)") },
                            minLines = 3,
                            maxLines = 8,
                            trailingIcon = {
                                PasteButton(onPasted = {
                                    cookieInput = it
                                    parsedCookies = CookieInspectorEngine.parseCookies(it)
                                })
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("cookie_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { parsedCookies = CookieInspectorEngine.parseCookies(cookieInput) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Analyze Cookies")
                            }
                            if (lastResponseCookies.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        cookieInput = lastResponseCookies
                                        parsedCookies = CookieInspectorEngine.parseCookies(lastResponseCookies)
                                    }
                                ) {
                                    Text("From HTTP Lab")
                                }
                            }
                        }
                    }
                }
            }

            if (parsedCookies.isEmpty()) {
                item {
                    Text(
                        "No cookie entries detected in input.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(parsedCookies) { cookie ->
                    CookieDetailCard(cookie)
                }
            }

            item { MotadevFooter() }
        }
    }
}

@Composable
private fun CookieDetailCard(cookie: ParsedCookie) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = cookie.name,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Value: ${cookie.value}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
            if (cookie.isSetCookieHeader) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = if (cookie.secure) "Secure" else "No Secure",
                        color = if (cookie.secure) StatusSuccess else StatusError
                    )
                    StatusBadge(
                        text = if (cookie.httpOnly) "HttpOnly" else "No HttpOnly",
                        color = if (cookie.httpOnly) StatusSuccess else StatusWarning
                    )
                    StatusBadge(
                        text = "SameSite: ${cookie.sameSite ?: "Unset"}",
                        color = if (cookie.sameSite != null) StatusInfo else StatusWarning
                    )
                }
                cookie.domain?.let { Text("Domain: $it", style = MaterialTheme.typography.bodySmall) }
                cookie.path?.let { Text("Path: $it", style = MaterialTheme.typography.bodySmall) }
                cookie.maxAge?.let { Text("Max-Age: $it", style = MaterialTheme.typography.bodySmall) }
                cookie.expires?.let { Text("Expires: $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (cookie.securityNotes.isNotEmpty()) {
                NoticeBanner(
                    title = "Attribute Notes",
                    message = cookie.securityNotes.joinToString("\n• ", prefix = "• "),
                    accentColor = StatusWarning
                )
            }
        }
    }
}
