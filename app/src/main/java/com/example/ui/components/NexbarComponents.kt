package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tools.http.KeyValueItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.ClipboardUtils
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexbarToolTopBar(
    title: String,
    subtitle: String? = null,
    isOfflineCapable: Boolean? = null,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    TopAppBar(
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isOfflineCapable != null) {
                        StatusBadge(
                            text = if (isOfflineCapable) "OFFLINE" else "NETWORK",
                            color = if (isOfflineCapable) StatusSuccess else StatusInfo
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Navigate back"
                    )
                }
            }
        },
        actions = {
            if (isFavorite != null && onToggleFavorite != null) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_favorite_tool_button")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun HttpStatusBadge(statusCode: Int?, modifier: Modifier = Modifier) {
    val color = when {
        statusCode == null -> StatusError
        statusCode in 200..299 -> StatusSuccess
        statusCode in 300..399 -> StatusWarning
        statusCode in 400..599 -> StatusError
        else -> StatusInfo
    }
    StatusBadge(
        text = statusCode?.toString() ?: "ERR",
        color = color,
        modifier = modifier
    )
}

@Composable
fun CopyIconButton(
    textToCopy: String,
    label: String = "Copied",
    modifier: Modifier = Modifier,
    enabled: Boolean = textToCopy.isNotEmpty()
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    IconButton(
        onClick = {
            ClipboardUtils.copyText(context, label, textToCopy)
            copied = true
            Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
        },
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
            contentDescription = "Copy $label",
            tint = if (copied) StatusSuccess else MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun PasteButton(
    onPasted: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            val text = ClipboardUtils.pasteText(context)
            if (!text.isNullOrEmpty()) {
                onPasted(text)
            } else {
                Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            }
        },
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            imageVector = Icons.Outlined.ContentPaste,
            contentDescription = "Paste from clipboard",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun MonoCodeBox(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    highlightJson: Boolean = false,
    horizontalScroll: Boolean = false,
    maxHeightLines: Int = Int.MAX_VALUE
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
    ) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CopyIconButton(textToCopy = text, label = title)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        val displayAnnotated = remember(text, highlightJson) {
            if (highlightJson) buildJsonAnnotatedString(text) else null
        }

        SelectionContainer {
            val baseMod = Modifier
                .fillMaxWidth()
                .let { if (horizontalScroll) it.horizontalScroll(rememberScrollState()) else it }
                .padding(12.dp)

            if (displayAnnotated != null) {
                Text(
                    text = displayAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        lineHeight = 18.sp
                    ),
                    maxLines = maxHeightLines,
                    modifier = baseMod
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = maxHeightLines,
                    modifier = baseMod
                )
            }
        }
    }
}

private fun buildJsonAnnotatedString(json: String) = buildAnnotatedString {
    val keyRegex = Regex(""""([^"]+)"\s*:""")
    val stringValRegex = Regex(""":\s*"([^"]*)"""")
    val numBoolNullRegex = Regex(""":\s*(-?\d+(?:\.\d+)?|true|false|null)\b""")

    val styles = mutableListOf<Triple<Int, Int, Color>>()
    keyRegex.findAll(json).forEach { m ->
        val g = m.groups[1]
        if (g != null) styles.add(Triple(g.range.first - 1, g.range.last + 2, Color(0xFF00E5FF)))
    }
    stringValRegex.findAll(json).forEach { m ->
        val g = m.groups[1]
        if (g != null) styles.add(Triple(g.range.first - 1, g.range.last + 2, Color(0xFF86EFAC)))
    }
    numBoolNullRegex.findAll(json).forEach { m ->
        val g = m.groups[1]
        if (g != null) styles.add(Triple(g.range.first, g.range.last + 1, Color(0xFFFBBF24)))
    }

    append(json)
    styles.forEach { (start, end, color) ->
        if (start >= 0 && end <= json.length && start < end) {
            addStyle(SpanStyle(color = color), start, end)
        }
    }
}

@Composable
fun KeyValueListEditor(
    items: List<KeyValueItem>,
    keyPlaceholder: String,
    valuePlaceholder: String,
    onItemsChange: (List<KeyValueItem>) -> Unit,
    addLabel: String = "Add Row",
    testTagPrefix: String = "kv"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = item.enabled,
                    onCheckedChange = { checked ->
                        onItemsChange(items.toMutableList().apply {
                            this[index] = item.copy(enabled = checked)
                        })
                    }
                )
                OutlinedTextField(
                    value = item.key,
                    onValueChange = { k ->
                        onItemsChange(items.toMutableList().apply {
                            this[index] = item.copy(key = k)
                        })
                    },
                    placeholder = { Text(keyPlaceholder, style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_key_$index")
                )
                OutlinedTextField(
                    value = item.value,
                    onValueChange = { v ->
                        onItemsChange(items.toMutableList().apply {
                            this[index] = item.copy(value = v)
                        })
                    },
                    placeholder = { Text(valuePlaceholder, style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("${testTagPrefix}_val_$index")
                )
                IconButton(
                    onClick = {
                        onItemsChange(items.toMutableList().apply { removeAt(index) })
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove row",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        OutlinedButton(
            onClick = { onItemsChange(items + KeyValueItem()) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("${testTagPrefix}_add_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(addLabel)
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (action != null) action()
    }
}

@Composable
fun NoticeBanner(
    title: String,
    message: String,
    accentColor: Color = StatusWarning,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun MotadevFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Text(
            text = "NEXBAR · Developed by Motadev",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Mobile Security Toolkit · Authorized Research & Diagnostics",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}
