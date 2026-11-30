package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tools.http.HttpClientEngine
import com.example.tools.http.HttpMethod
import com.example.tools.http.RequestBodyType
import com.example.ui.HttpLabUiState
import com.example.ui.components.CopyIconButton
import com.example.ui.components.HttpStatusBadge
import com.example.ui.components.KeyValueListEditor
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.ClipboardUtils
import com.example.utils.FormatUtils
import com.example.utils.SensitiveDataSanitizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HttpLabScreen(
    uiState: HttpLabUiState,
    defaultSaveSensitive: Boolean,
    onUpdateConfig: ((com.example.tools.http.HttpRequestConfig) -> com.example.tools.http.HttpRequestConfig) -> Unit,
    onSendRequest: () -> Unit,
    onCancelRequest: () -> Unit,
    onSaveRequest: (name: String, persistSensitive: Boolean) -> Unit,
    onOpenCurlImporter: () -> Unit,
    onInspectResponseCookies: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = uiState.config

    var methodDropdownExpanded by remember { mutableStateOf(false) }
    var requestSectionTab by remember { mutableIntStateOf(0) } // 0=Params, 1=Headers, 2=Body, 3=Options
    var responseTab by remember { mutableIntStateOf(0) } // 0=Body, 1=Headers, 2=Info
    var prettyJsonEnabled by remember { mutableStateOf(true) }
    var responseSearchQuery by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCurlExportDialog by remember { mutableStateOf(false) }

    val curlCommand = remember(config) { HttpClientEngine.exportAsCurl(config) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("http_lab_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("HTTP Request Lab", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Live OkHttp client · TLS verified",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenCurlImporter,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import cURL", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (!uiState.statusBanner.isNullOrBlank()) {
            item {
                NoticeBanner(
                    title = "Request Loaded",
                    message = uiState.statusBanner,
                    accentColor = StatusInfo
                )
            }
        }

        // Method + URL Card
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            OutlinedButton(
                                onClick = { methodDropdownExpanded = true },
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("http_method_selector")
                            ) {
                                Text(
                                    text = config.method.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = methodDropdownExpanded,
                                onDismissRequest = { methodDropdownExpanded = false }
                            ) {
                                HttpMethod.entries.forEach { method ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                method.name,
                                                fontFamily = JetBrainsMonoFontFamily
                                            )
                                        },
                                        onClick = {
                                            onUpdateConfig { it.copy(method = method) }
                                            methodDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = config.url,
                            onValueChange = { url -> onUpdateConfig { it.copy(url = url) } },
                            label = { Text("Target URL") },
                            placeholder = { Text("https://api.example.com/v1/status") },
                            trailingIcon = {
                                PasteButton(onPasted = { pasted ->
                                    onUpdateConfig { it.copy(url = pasted.trim()) }
                                })
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("http_url_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.isSending) {
                            Button(
                                onClick = onCancelRequest,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("http_cancel_button")
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cancel Request")
                            }
                        } else {
                            Button(
                                onClick = onSendRequest,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("http_send_button")
                            ) {
                                Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send Request")
                            }
                        }

                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.testTag("http_save_button")
                        ) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save request", modifier = Modifier.size(18.dp))
                        }

                        OutlinedButton(
                            onClick = { showCurlExportDialog = true },
                            modifier = Modifier.testTag("http_export_curl_button")
                        ) {
                            Text("cURL", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (uiState.isSending) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                "Executing ${config.method.name} request...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Request Configuration Tabs
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrimaryTabRow(
                        selectedTabIndex = requestSectionTab,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Tab(
                            selected = requestSectionTab == 0,
                            onClick = { requestSectionTab = 0 },
                            text = { Text("Params (${config.queryParams.count { it.enabled && it.key.isNotBlank() }})", style = MaterialTheme.typography.labelMedium) }
                        )
                        Tab(
                            selected = requestSectionTab == 1,
                            onClick = { requestSectionTab = 1 },
                            text = { Text("Headers (${config.headers.count { it.enabled && it.key.isNotBlank() }})", style = MaterialTheme.typography.labelMedium) }
                        )
                        Tab(
                            selected = requestSectionTab == 2,
                            onClick = { requestSectionTab = 2 },
                            text = { Text("Body", style = MaterialTheme.typography.labelMedium) }
                        )
                        Tab(
                            selected = requestSectionTab == 3,
                            onClick = { requestSectionTab = 3 },
                            text = { Text("Options", style = MaterialTheme.typography.labelMedium) }
                        )
                    }

                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (requestSectionTab) {
                            0 -> KeyValueListEditor(
                                items = config.queryParams,
                                keyPlaceholder = "Param",
                                valuePlaceholder = "Value",
                                onItemsChange = { updated -> onUpdateConfig { it.copy(queryParams = updated) } },
                                addLabel = "Add Query Param",
                                testTagPrefix = "http_param"
                            )
                            1 -> KeyValueListEditor(
                                items = config.headers,
                                keyPlaceholder = "Header Name",
                                valuePlaceholder = "Value",
                                onItemsChange = { updated -> onUpdateConfig { it.copy(headers = updated) } },
                                addLabel = "Add Header",
                                testTagPrefix = "http_header"
                            )
                            2 -> {
                                if (!config.method.supportsBody) {
                                    Text(
                                        text = "${config.method.name} requests typically do not send a request body.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RequestBodyType.entries.forEach { bt ->
                                            FilterChip(
                                                selected = config.bodyType == bt,
                                                onClick = { onUpdateConfig { it.copy(bodyType = bt) } },
                                                label = { Text(bt.label) }
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = config.contentTypeOverride,
                                        onValueChange = { ct -> onUpdateConfig { it.copy(contentTypeOverride = ct) } },
                                        label = { Text("Content-Type (optional override)") },
                                        placeholder = { Text(config.bodyType.defaultContentType) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = config.bodyContent,
                                        onValueChange = { body -> onUpdateConfig { it.copy(bodyContent = body) } },
                                        label = { Text("Request Body (${config.bodyType.label})") },
                                        placeholder = {
                                            Text(
                                                when (config.bodyType) {
                                                    RequestBodyType.JSON -> "{\"key\": \"value\"}"
                                                    RequestBodyType.FORM_URL_ENCODED -> "key1=val1&key2=val2"
                                                    RequestBodyType.RAW -> "Raw payload content"
                                                }
                                            )
                                        },
                                        minLines = 4,
                                        maxLines = 10,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("http_body_input")
                                    )
                                }
                            }
                            3 -> {
                                OutlinedTextField(
                                    value = config.userAgent,
                                    onValueChange = { ua -> onUpdateConfig { it.copy(userAgent = ua) } },
                                    label = { Text("User-Agent") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Follow Redirects", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Automatically follow 3xx responses",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = config.followRedirects,
                                        onCheckedChange = { follow -> onUpdateConfig { it.copy(followRedirects = follow) } }
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Timeout: ${config.timeoutSeconds} seconds",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Slider(
                                        value = config.timeoutSeconds.toFloat(),
                                        onValueChange = { v -> onUpdateConfig { it.copy(timeoutSeconds = v.toInt()) } },
                                        valueRange = 5f..60f,
                                        steps = 10
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Error Banner if request failed
        if (uiState.errorTitle != null && uiState.errorMessage != null) {
            item {
                NoticeBanner(
                    title = uiState.errorTitle,
                    message = uiState.errorMessage,
                    accentColor = StatusError,
                    modifier = Modifier.testTag("http_error_banner")
                )
            }
        }

        // Response Inspector
        uiState.response?.let { resp ->
            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("http_response_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Response Meta Header
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HttpStatusBadge(statusCode = resp.statusCode)
                                    Text(
                                        text = resp.statusMessage,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(text = "${resp.durationMs} ms", color = StatusInfo)
                                    StatusBadge(text = FormatUtils.formatByteSize(resp.sizeBytes), color = StatusSuccess)
                                }
                            }

                            Text(
                                text = "${resp.protocol} · ${resp.contentType.ifBlank { "No Content-Type" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val hasSetCookies = resp.headers.any { it.first.equals("Set-Cookie", ignoreCase = true) }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val content = if (prettyJsonEnabled && resp.prettyJson != null) resp.prettyJson else resp.bodyText
                                        ClipboardUtils.copyText(context, "HTTP Response Body", content)
                                        Toast.makeText(context, "Response body copied", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("Copy Body", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val hdrs = resp.headers.joinToString("\n") { "${it.first}: ${it.second}" }
                                        ClipboardUtils.copyText(context, "HTTP Response Headers", hdrs)
                                        Toast.makeText(context, "Response headers copied", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text("Copy Headers", style = MaterialTheme.typography.labelMedium)
                                }
                                if (resp.isJson && resp.prettyJson != null) {
                                    FilterChip(
                                        selected = prettyJsonEnabled,
                                        onClick = { prettyJsonEnabled = !prettyJsonEnabled },
                                        leadingIcon = { Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Pretty JSON") }
                                    )
                                }
                                if (hasSetCookies) {
                                    OutlinedButton(
                                        onClick = {
                                            val cookies = resp.headers
                                                .filter { it.first.equals("Set-Cookie", ignoreCase = true) }
                                                .joinToString("\n") { "Set-Cookie: ${it.second}" }
                                            onInspectResponseCookies(cookies)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Cookie, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Inspect Cookies", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        PrimaryTabRow(
                            selectedTabIndex = responseTab,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Tab(selected = responseTab == 0, onClick = { responseTab = 0 }, text = { Text("Body") })
                            Tab(selected = responseTab == 1, onClick = { responseTab = 1 }, text = { Text("Headers (${resp.headers.size})") })
                            Tab(selected = responseTab == 2, onClick = { responseTab = 2 }, text = { Text("Info") })
                        }

                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            when (responseTab) {
                                0 -> {
                                    val displayBody = if (prettyJsonEnabled && resp.prettyJson != null) {
                                        resp.prettyJson
                                    } else {
                                        resp.bodyText
                                    }
                                    if (displayBody.isEmpty()) {
                                        Text(
                                            "Response returned an empty body (0 bytes).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = responseSearchQuery,
                                            onValueChange = { responseSearchQuery = it },
                                            placeholder = { Text("Search response text...") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (responseSearchQuery.isNotBlank()) {
                                            val count = Regex(Regex.escape(responseSearchQuery), RegexOption.IGNORE_CASE)
                                                .findAll(displayBody).count()
                                            Text(
                                                text = "$count match(es) found",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        val shownText = if (responseSearchQuery.isBlank()) {
                                            displayBody.take(50000)
                                        } else {
                                            displayBody.lines()
                                                .filter { it.contains(responseSearchQuery, ignoreCase = true) }
                                                .joinToString("\n")
                                                .ifEmpty { "No lines matched \"$responseSearchQuery\"." }
                                        }
                                        MonoCodeBox(
                                            text = shownText,
                                            highlightJson = resp.isJson && prettyJsonEnabled && responseSearchQuery.isBlank(),
                                            horizontalScroll = false
                                        )
                                    }
                                }
                                1 -> {
                                    if (resp.headers.isEmpty()) {
                                        Text("No response headers returned.", style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        resp.headers.forEachIndexed { idx, (k, v) ->
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = k,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = v,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (idx < resp.headers.lastIndex) {
                                                    HorizontalDivider(
                                                        color = MaterialTheme.colorScheme.outlineVariant,
                                                        modifier = Modifier.padding(vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                2 -> {
                                    InfoRow("Final URL", resp.finalUrl)
                                    InfoRow("Status", "${resp.statusCode} ${resp.statusMessage}")
                                    InfoRow("Protocol", resp.protocol)
                                    InfoRow("Duration", "${resp.durationMs} ms")
                                    InfoRow("Payload Size", "${resp.sizeBytes} bytes (${FormatUtils.formatByteSize(resp.sizeBytes)})")
                                    InfoRow("Redirects Followed", resp.redirectCount.toString())
                                    InfoRow("TLS Protocol", resp.tlsProtocol ?: "Not applicable (HTTP)")
                                    InfoRow("TLS Cipher Suite", resp.tlsCipherSuite ?: "Not applicable")
                                }
                            }
                        }
                    }
                }
            }
        }

        item { MotadevFooter() }
    }

    if (showCurlExportDialog) {
        AlertDialog(
            onDismissRequest = { showCurlExportDialog = false },
            title = { Text("Export Request as cURL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoCodeBox(text = curlCommand, title = "cURL Command")
                }
            },
            confirmButton = {
                Button(onClick = {
                    ClipboardUtils.copyText(context, "cURL Command", curlCommand)
                    Toast.makeText(context, "cURL copied to clipboard", Toast.LENGTH_SHORT).show()
                    showCurlExportDialog = false
                }) {
                    Text("Copy & Close")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCurlExportDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSaveDialog) {
        var reqName by remember { mutableStateOf("${config.method.name} ${config.url.take(30)}") }
        val hasSensitive = remember(config) {
            SensitiveDataSanitizer.containsSensitiveData(
                config.headers.map { it.key to it.value },
                config.bodyContent
            )
        }
        var persistSensitive by remember { mutableStateOf(defaultSaveSensitive) }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Request to Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = reqName,
                        onValueChange = { reqName = it },
                        label = { Text("Request Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (hasSensitive) {
                        NoticeBanner(
                            title = "Sensitive Headers/Body Detected",
                            message = "Authorization headers, cookies, or credential fields are redacted by default before local storage.",
                            accentColor = StatusWarning
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = persistSensitive,
                                onCheckedChange = { persistSensitive = it }
                            )
                            Text(
                                text = "Save sensitive data encrypted via Android Keystore",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveRequest(reqName, persistSensitive)
                    showSaveDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
        )
    }
}
