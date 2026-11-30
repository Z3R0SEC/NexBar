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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tools.regex.RegexEngine
import com.example.tools.regex.RegexFlags
import com.example.ui.components.MonoCodeBox
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NexbarToolTopBar
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@Composable
fun RegexLabScreen(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    var pattern by remember { mutableStateOf("""(\w+)@([a-z0-9.-]+\.[a-z]{2,})""") }
    var testText by remember { mutableStateOf("Contact security@motadev.local or admin@example.org for audit notes.") }
    var replaceMode by remember { mutableStateOf(false) }
    var replacement by remember { mutableStateOf("[REDACTED_EMAIL]") }
    var caseInsensitive by remember { mutableStateOf(true) }
    var multiline by remember { mutableStateOf(false) }
    var dotAll by remember { mutableStateOf(false) }

    val eval = remember(pattern, testText, replaceMode, replacement, caseInsensitive, multiline, dotAll) {
        RegexEngine.evaluate(
            pattern = pattern,
            inputText = testText,
            flags = RegexFlags(caseInsensitive, multiline, dotAll),
            replacement = if (replaceMode) replacement else null
        )
    }

    val highlightColor = MaterialTheme.colorScheme.primary
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightedAnnotated = remember(testText, eval.matches) {
        buildAnnotatedString {
            append(testText)
            eval.matches.forEach { m ->
                if (m.start >= 0 && m.end <= testText.length && m.start < m.end) {
                    addStyle(
                        SpanStyle(
                            color = highlightColor,
                            background = highlightBg,
                            fontWeight = FontWeight.Bold
                        ),
                        m.start,
                        m.end
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            NexbarToolTopBar(
                title = "Regex Lab",
                subtitle = "Live Pattern Tester, Capture Groups & Replace",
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
                .testTag("regex_lab_screen"),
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
                            value = pattern,
                            onValueChange = { pattern = it },
                            label = { Text("Regular Expression") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("regex_pattern_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = caseInsensitive,
                                onClick = { caseInsensitive = !caseInsensitive },
                                label = { Text("i (IgnoreCase)") }
                            )
                            FilterChip(
                                selected = multiline,
                                onClick = { multiline = !multiline },
                                label = { Text("m (Multiline)") }
                            )
                            FilterChip(
                                selected = dotAll,
                                onClick = { dotAll = !dotAll },
                                label = { Text("s (DotAll)") }
                            )
                        }

                        OutlinedTextField(
                            value = testText,
                            onValueChange = { testText = it },
                            label = { Text("Test String") },
                            minLines = 3,
                            maxLines = 8,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.fillMaxWidth().testTag("regex_test_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Replace Mode", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = replaceMode, onCheckedChange = { replaceMode = it })
                        }

                        if (replaceMode) {
                            OutlinedTextField(
                                value = replacement,
                                onValueChange = { replacement = it },
                                label = { Text("Replacement String (supports \$1, \$2)") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (!eval.isValidPattern && eval.errorMessage != null) {
                item {
                    NoticeBanner(title = "Invalid Regex Syntax", message = eval.errorMessage, accentColor = StatusError)
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            text = "${eval.matches.size} Match(es)",
                            color = if (eval.matches.isNotEmpty()) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusBadge(text = "${eval.elapsedMicros} µs", color = MaterialTheme.colorScheme.primary)
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Match Highlighting", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = highlightedAnnotated,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                        }
                    }
                }

                if (replaceMode && eval.replacedText != null) {
                    item {
                        MonoCodeBox(text = eval.replacedText, title = "Replaced Output")
                    }
                }

                if (eval.matches.isNotEmpty()) {
                    item { SectionTitle("Captured Matches") }
                    items(eval.matches, key = { "${it.matchIndex}_${it.start}" }) { m ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Match #${m.matchIndex + 1} [${m.start}..${m.end}]: ${m.value}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                m.groups.forEach { (gIdx, gVal) ->
                                    Text(
                                        text = "Group $gIdx: ${gVal ?: "<null>"}",
                                        style = MaterialTheme.typography.labelSmall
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
