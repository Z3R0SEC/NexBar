package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.AppSettings
import com.example.ui.components.MotadevFooter
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionTitle
import com.example.ui.theme.AccentColorPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.ThemeMode
import com.example.utils.ClipboardUtils
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: AppSettings,
    appVersion: String,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentPreset: (AccentColorPreset) -> Unit,
    onSetTimeoutSeconds: (Int) -> Unit,
    onSetDefaultUserAgent: (String) -> Unit,
    onSetFollowRedirects: (Boolean) -> Unit,
    onSetSaveSensitiveOptIn: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onExportSettingsJson: suspend () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uaInput by remember(settings.defaultUserAgent) { mutableStateOf(settings.defaultUserAgent) }
    var showSensitiveWarningDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onExportSettingsJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "Settings exported", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        // Appearance
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionTitle("Appearance")
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AccentColorPreset.entries.forEach { preset ->
                            val selected = settings.accentPreset == preset
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSetAccentPreset(preset) }
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) preset.darkPrimary else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(preset.darkPrimary)
                                )
                                Text(preset.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (selected) {
                                    Text("Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Network Defaults
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionTitle("Networking Defaults")
                    Column {
                        Text(
                            "Default Request Timeout: ${settings.requestTimeoutSeconds}s",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = settings.requestTimeoutSeconds.toFloat(),
                            onValueChange = { onSetTimeoutSeconds(it.toInt()) },
                            valueRange = 5f..60f,
                            steps = 10
                        )
                    }

                    OutlinedTextField(
                        value = uaInput,
                        onValueChange = { uaInput = it },
                        label = { Text("Default User-Agent") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            onSetDefaultUserAgent(uaInput)
                            Toast.makeText(context, "Default User-Agent updated", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Apply User-Agent")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Follow Redirects by Default", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Applies to new HTTP Lab sessions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.followRedirectsByDefault,
                            onCheckedChange = onSetFollowRedirects
                        )
                    }
                }
            }
        }

        // Privacy & Data Security
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionTitle("Privacy & Data Architecture")
                    NoticeBanner(
                        title = "Local-First · Zero Telemetry",
                        message = "NEXBAR collects no analytics, telemetry, or target tracking. Network traffic goes solely to targets you request (or explicitly labeled DoH/RDAP lookup providers when you run DNS/IP tools). Sensitive Authorization headers, Cookies, and credential payloads are redacted before persistence unless you opt in below.",
                        accentColor = StatusSuccess
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusWarning)
                                Text("Save Sensitive Auth/Cookies (Encrypted)", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "Disabled by default. When enabled, auth headers & cookies are encrypted via Android Keystore AES-GCM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.saveSensitiveDataOptIn,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) showSensitiveWarningDialog = true
                                else onSetSaveSensitiveOptIn(false)
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showClearHistoryDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear History")
                        }
                        OutlinedButton(
                            onClick = { exportFileLauncher.launch("nexbar_settings.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                    }

                    TextButton(
                        onClick = {
                            scope.launch {
                                val json = onExportSettingsJson()
                                ClipboardUtils.copyText(context, "NEXBAR Settings", json)
                                Toast.makeText(context, "Settings JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Copy Settings JSON to Clipboard")
                    }
                }
            }
        }

        // About NEXBAR
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexbar_logo),
                        contentDescription = "NEXBAR emblem",
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Text("NEXBAR", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Mobile Security Toolkit", style = MaterialTheme.typography.titleSmall)
                    Text("Version $appVersion", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Developed by Motadev", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(
                        "Intended strictly for authorized security diagnostics, owned applications, API debugging, and educational research.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { MotadevFooter() }
    }

    if (showSensitiveWarningDialog) {
        AlertDialog(
            onDismissRequest = { showSensitiveWarningDialog = false },
            title = { Text("Enable Encrypted Sensitive Storage?") },
            text = {
                Text(
                    "By default, NEXBAR redacts Authorization headers, Cookies, and password fields before writing to local history. Enabling this option stores those fields locally encrypted with Android Keystore AES-256-GCM so you can replay authenticated requests."
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSetSaveSensitiveOptIn(true)
                    showSensitiveWarningDialog = false
                }) {
                    Text("Enable Encrypted Storage")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSensitiveWarningDialog = false }) { Text("Keep Redacted") }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Local History?") },
            text = { Text("All recorded diagnostic and HTTP request history entries will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}
