package dev.serverpulse.app.ui.main

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.serverpulse.app.data.AlertSettings
import dev.serverpulse.app.data.ServerProfile
import dev.serverpulse.app.ui.theme.AccentCyan
import dev.serverpulse.app.ui.theme.BorderSubtle
import dev.serverpulse.app.ui.theme.ObsidianBg
import dev.serverpulse.app.ui.theme.StatusAmber
import dev.serverpulse.app.ui.theme.StatusGreen
import dev.serverpulse.app.ui.theme.StatusRed
import dev.serverpulse.app.ui.theme.SurfaceElevated
import dev.serverpulse.app.ui.theme.TextPrimary
import dev.serverpulse.app.ui.theme.TextSecondary

@Composable
fun AlertSettingsDialog(
    initial: AlertSettings,
    servers: List<ServerProfile>,
    onDismiss: () -> Unit,
    onSave: (AlertSettings) -> Unit,
    onOpenSetupGuide: () -> Unit,
    onOpenExportImport: () -> Unit
) {
    val context = LocalContext.current
    var interval by remember { mutableIntStateOf(initial.intervalMinutes) }
    var cpuTemp by remember { mutableStateOf(initial.cpuTempThresholdC.toString()) }
    var hddTemp by remember { mutableStateOf(initial.hddTempThresholdC.toString()) }
    var pinnedId by remember { mutableStateOf(initial.pinnedServerId) }
    var permissionHint by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            permissionHint = "Notification permission denied — alerts won't appear until enabled in system settings."
        } else {
            permissionHint = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Settings & Alerts", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Background Health Check", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, label) ->
                        FilterChip(
                            selected = interval == mins,
                            onClick = {
                                interval = mins
                                if (mins > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                permissionHint?.let {
                    Text(it, color = StatusAmber, fontSize = 11.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cpuTemp,
                        onValueChange = { cpuTemp = it.filter(Char::isDigit).take(3) },
                        label = { Text("CPU °C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hddTemp,
                        onValueChange = { hddTemp = it.filter(Char::isDigit).take(3) },
                        label = { Text("HDD °C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (servers.isNotEmpty()) {
                    Text("Widget Pinned Server", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        servers.forEach { srv ->
                            FilterChip(
                                selected = pinnedId == srv.id || (pinnedId == null && srv == servers.first()),
                                onClick = { pinnedId = srv.id },
                                label = { Text(srv.name, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenSetupGuide,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text("Setup Guide", color = AccentCyan, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onOpenExportImport,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text("Export/Import", color = AccentCyan, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AlertSettings(
                            intervalMinutes = interval,
                            cpuTempThresholdC = cpuTemp.toIntOrNull() ?: 80,
                            hddTempThresholdC = hddTemp.toIntOrNull() ?: 55,
                            pinnedServerId = pinnedId
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) {
                Text("Save", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun PowerConfirmDialog(
    serverName: String,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val keyword = action.uppercase()
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim().equals(keyword, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                "${action.replaceFirstChar { it.uppercase() }} $serverName?",
                color = StatusRed,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This will immediately $action $serverName. Type $keyword below to confirm.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Type $keyword") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = matches,
                colors = ButtonDefaults.buttonColors(containerColor = StatusRed)
            ) {
                Text(keyword, color = ObsidianBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun SetupGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val installerCmd = "sudo bash install.sh"
    val qrCmd = "python3 /opt/serverpulse-api/server.py --show-qr"
    var copiedMsg by remember { mutableStateOf<String?>(null) }

    fun copy(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        copiedMsg = "Copied $label command"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Agent Setup Guide", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Install the zero-dependency Python 3 companion agent on any Linux server:",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        installerCmd,
                        color = AccentCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedButton(
                    onClick = { copy("installer", installerCmd) },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text("Copy Installer Command", color = AccentCyan, fontSize = 12.sp)
                }
                Text(
                    "Print the pairing URI & ASCII QR code on the server:",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        qrCmd,
                        color = AccentCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedButton(
                    onClick = { copy("QR", qrCmd) },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text("Copy Pairing Command", color = AccentCyan, fontSize = 12.sp)
                }
                copiedMsg?.let {
                    Text(it, color = StatusGreen, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) {
                Text("Done", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun ExportImportDialog(
    onDismiss: () -> Unit,
    onExport: (Boolean) -> String,
    onImport: (String) -> String?
) {
    val context = LocalContext.current
    var includeTokens by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Export / Import Servers", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Export", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeTokens, onCheckedChange = { includeTokens = it })
                    Text("Include bearer tokens (sensitive!)", color = TextSecondary, fontSize = 12.sp)
                }
                if (includeTokens) {
                    Text(
                        "Warning: Exported JSON will contain plaintext API tokens. Share only over a secure channel.",
                        color = StatusAmber,
                        fontSize = 11.sp
                    )
                }
                OutlinedButton(
                    onClick = {
                        val json = onExport(includeTokens)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("serverpulse-servers", json))
                        feedback = true to "Exported servers JSON to clipboard."
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text("Copy Export JSON", color = AccentCyan, fontSize = 12.sp)
                }

                HorizontalDivider(color = BorderSubtle)
                Text("Import", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                OutlinedTextField(
                    value = importText,
                    onValueChange = {
                        importText = it
                        feedback = null
                    },
                    label = { Text("Paste exported JSON") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 160.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )
                Button(
                    onClick = {
                        val err = onImport(importText)
                        if (err != null) {
                            feedback = false to err
                        } else {
                            onDismiss()
                        }
                    },
                    enabled = importText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                ) {
                    Text("Import Servers", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
                }
                feedback?.let { (ok, msg) ->
                    Text(msg, color = if (ok) StatusGreen else StatusRed, fontSize = 11.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextSecondary)
            }
        },
        confirmButton = {}
    )
}

@Composable
fun UninstallConfirmDialog(
    appName: String,
    appType: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim() == appName
    val verb = if (appType == "service") "Disable" else "Uninstall"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("$verb $appName?", color = StatusRed, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (appType == "service") {
                        "This stops and disables systemd service \"$appName\". Type the exact name below to confirm."
                    } else {
                        "This removes $appType package \"$appName\" from the server. Type the exact name below to confirm."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Type $appName") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = matches,
                colors = ButtonDefaults.buttonColors(containerColor = StatusRed)
            ) {
                Text(verb, color = ObsidianBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
