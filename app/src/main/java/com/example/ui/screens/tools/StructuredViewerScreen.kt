package com.example.ui.screens.tools

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.viewinterop.AndroidView
import com.example.tools.json.StructuredViewerEngine
import com.example.tools.json.ViewerFormat
import com.example.tools.json.ViewerValidationResult
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PasteButton
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StructuredViewerScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    var format by remember { mutableStateOf(ViewerFormat.JSON) }
    var inputText by remember { mutableStateOf("{\"service\":\"nexbar\",\"status\":\"ok\",\"modules\":[\"http\",\"dns\",\"tls\"]}") }
    var result by remember { mutableStateOf<ViewerValidationResult?>(StructuredViewerEngine.formatJson(inputText)) }
    var showHtmlPreview by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "JSON / HTML / XML Viewer",
                subtitle = "Format, Validate, Minify & Sandboxed Preview",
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
                .testTag("structured_viewer_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ViewerFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = {
                                format = f
                                showHtmlPreview = false
                                result = null
                            },
                            label = { Text(f.label) }
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("${format.label} Source") },
                            minLines = 5,
                            maxLines = 12,
                            trailingIcon = { PasteButton(onPasted = { inputText = it }) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("viewer_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    result = when (format) {
                                        ViewerFormat.JSON -> StructuredViewerEngine.formatJson(inputText)
                                        ViewerFormat.XML -> StructuredViewerEngine.formatAndValidateXml(inputText)
                                        ViewerFormat.HTML -> StructuredViewerEngine.formatHtml(inputText)
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("viewer_format_button")
                            ) {
                                Text("Format & Validate")
                            }

                            if (format == ViewerFormat.JSON) {
                                OutlinedButton(
                                    onClick = { result = StructuredViewerEngine.minifyJson(inputText) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Minify")
                                }
                            } else if (format == ViewerFormat.HTML) {
                                OutlinedButton(
                                    onClick = { showHtmlPreview = !showHtmlPreview },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (showHtmlPreview) "Show Source" else "Preview")
                                }
                            }
                        }
                    }
                }
            }

            result?.let { res ->
                item {
                    NoticeBanner(
                        title = if (res.isValid) "Validation Passed" else "Parse Error",
                        message = res.statusMessage,
                        accentColor = if (res.isValid) StatusSuccess else StatusError
                    )
                }

                if (format == ViewerFormat.HTML && showHtmlPreview) {
                    item {
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Sandboxed HTML Preview (JavaScript & external navigation disabled)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AndroidView(
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            settings.javaScriptEnabled = false
                                            settings.allowFileAccess = false
                                            settings.allowContentAccess = false
                                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean = true
                                            }
                                        }
                                    },
                                    update = { webView ->
                                        webView.loadDataWithBaseURL(
                                            null,
                                            inputText,
                                            "text/html",
                                            "UTF-8",
                                            null
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().height(260.dp)
                                )
                            }
                        }
                    }
                } else if (res.formattedText.isNotEmpty()) {
                    item {
                        MonoCodeBox(
                            text = res.formattedText,
                            title = "Formatted ${format.label}",
                            highlightJson = format == ViewerFormat.JSON && res.isValid
                        )
                    }
                }
            }

            item { MotadevFooter() }
        }
    }
}
