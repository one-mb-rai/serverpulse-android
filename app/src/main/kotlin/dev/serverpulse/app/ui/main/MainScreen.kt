package dev.serverpulse.app.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.serverpulse.app.data.BackupStatus
import dev.serverpulse.app.data.ConnectionTestResult
import dev.serverpulse.app.data.DockerContainer
import dev.serverpulse.app.data.DriveInfo
import dev.serverpulse.app.data.FilesystemInfo
import dev.serverpulse.app.data.GpuInfo
import dev.serverpulse.app.data.PairingParseResult
import dev.serverpulse.app.data.PairingUriParser
import dev.serverpulse.app.data.QuickLink
import dev.serverpulse.app.data.RemoteNasStatus
import dev.serverpulse.app.data.ServerApp
import dev.serverpulse.app.data.ServerProfile
import dev.serverpulse.app.data.ServerStatus
import dev.serverpulse.app.data.ThermalInfo
import dev.serverpulse.app.ui.theme.AccentCyan
import dev.serverpulse.app.ui.theme.BorderSubtle
import dev.serverpulse.app.ui.theme.ObsidianBg
import dev.serverpulse.app.ui.theme.StatusAmber
import dev.serverpulse.app.ui.theme.StatusGreen
import dev.serverpulse.app.ui.theme.StatusRed
import dev.serverpulse.app.ui.theme.StatusSlate
import dev.serverpulse.app.ui.theme.SurfaceCard
import dev.serverpulse.app.ui.theme.SurfaceElevated
import dev.serverpulse.app.ui.theme.TextPrimary
import dev.serverpulse.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainScreenViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var serverMenuOpen by remember { mutableStateOf(false) }
    var showManageServers by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<ServerProfile?>(null) }
    var showAddServerDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSetupGuide by remember { mutableStateOf(false) }
    var showExportImport by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<ConfirmAction?>(null) }
    var pendingRemoteStandby by remember { mutableStateOf<RemoteNasStatus?>(null) }
    var pendingDockerAction by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingAppAction by remember { mutableStateOf<Pair<ServerApp, String>?>(null) }
    var pendingUninstallApp by remember { mutableStateOf<ServerApp?>(null) }
    var pendingPowerAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBg,
                    titleContentColor = TextPrimary
                ),
                title = {
                    val active = state.selectedServer
                    if (active == null) {
                        Text(
                            "ServerPulse",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    } else {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { serverMenuOpen = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                StatusDot(
                                    color = when {
                                        state.error != null -> StatusRed
                                        state.status != null -> StatusGreen
                                        else -> StatusSlate
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${active.name} ▾",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val via = state.status?.connectedVia?.takeIf { it.isNotBlank() }
                                    val updatedAgo = rememberUpdatedAgo(state.lastUpdatedMs)
                                    val subtitle = buildList {
                                        if (via != null) add("via $via")
                                        if (updatedAgo != null) add(updatedAgo)
                                    }.joinToString(" · ")
                                    if (subtitle.isNotEmpty()) {
                                        Text(
                                            text = subtitle,
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = serverMenuOpen,
                                onDismissRequest = { serverMenuOpen = false },
                                containerColor = SurfaceElevated
                            ) {
                                state.servers.forEach { srv ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    srv.name,
                                                    fontWeight = if (srv.id == active.id) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                                    color = if (srv.id == active.id) AccentCyan else TextPrimary
                                                )
                                            }
                                        },
                                        onClick = {
                                            serverMenuOpen = false
                                            viewModel.selectServer(srv.id)
                                        }
                                    )
                                }
                                HorizontalDivider(color = BorderSubtle)
                                DropdownMenuItem(
                                    text = { Text("+ Add Server", color = AccentCyan) },
                                    onClick = {
                                        serverMenuOpen = false
                                        viewModel.clearTestResult()
                                        editingServer = null
                                        showAddServerDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Manage Servers", color = TextSecondary) },
                                    onClick = {
                                        serverMenuOpen = false
                                        showManageServers = true
                                    }
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (state.selectedServer != null) {
                        TextButton(onClick = { viewModel.toggleAutoRefresh() }) {
                            Text(
                                text = if (state.autoRefresh) "LIVE" else "PAUSED",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.autoRefresh) StatusGreen else TextSecondary
                            )
                        }
                        TextButton(
                            onClick = { viewModel.refreshNow() },
                            enabled = !state.isLoading
                        ) {
                            Text(
                                text = if (state.isLoading) "…" else "↻",
                                fontSize = 20.sp,
                                color = AccentCyan
                            )
                        }
                    }
                    TextButton(onClick = { showSettingsDialog = true }) {
                        Text(
                            text = "⚙",
                            fontSize = 18.sp,
                            color = TextSecondary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.servers.isEmpty()) {
            EmptyOnboarding(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                onAddServer = {
                    viewModel.clearTestResult()
                    editingServer = null
                    showAddServerDialog = true
                },
                onOpenSetupGuide = { showSetupGuide = true }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val hasDocker = state.status?.capabilities?.docker == true
                val hasApps = state.status?.capabilities?.apps == true
                val tabs = remember(hasDocker, hasApps) {
                    buildList {
                        add("overview" to "Overview")
                        add("remote" to "Remote & Backup")
                        if (hasApps) add("apps" to "Apps")
                        if (hasDocker) add("docker" to "Containers")
                    }
                }
                if (selectedTab >= tabs.size) selectedTab = 0

                if (tabs.size >= 3) {
                    PrimaryScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = ObsidianBg,
                        contentColor = AccentCyan,
                        edgePadding = 12.dp,
                        divider = { HorizontalDivider(color = BorderSubtle) }
                    ) {
                        tabs.forEachIndexed { idx, (_, title) ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = {
                                    Text(
                                        title,
                                        fontWeight = if (selectedTab == idx) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                } else {
                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = ObsidianBg,
                        contentColor = AccentCyan,
                        divider = { HorizontalDivider(color = BorderSubtle) }
                    ) {
                        tabs.forEachIndexed { idx, (_, title) ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = {
                                    Text(
                                        title,
                                        fontWeight = if (selectedTab == idx) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }

                when (tabs.getOrNull(selectedTab)?.first) {
                    "overview" -> OverviewTab(
                        state = state,
                        onRefresh = { viewModel.refreshNow() },
                        onSpinDownDrives = { confirmAction = ConfirmAction.SPIN_DOWN_LOCAL },
                        onRetry = { viewModel.refreshNow() },
                        onEditServer = {
                            viewModel.clearTestResult()
                            editingServer = state.selectedServer
                            showAddServerDialog = true
                        },
                        onPowerAction = { action -> pendingPowerAction = action }
                    )
                    "remote" -> RemoteAndBackupTab(
                        state = state,
                        onRefresh = { viewModel.refreshNow() },
                        onSpinDownRemote = { target -> pendingRemoteStandby = target },
                        onRunBackup = { confirmAction = ConfirmAction.RUN_BACKUP },
                        onViewSystemLog = { unit -> viewModel.loadSystemLogs(unit) }
                    )
                    "apps" -> AppsTab(
                        state = state,
                        onRefresh = { viewModel.refreshNow() },
                        onStart = { app -> viewModel.runAppAction(app, "start") },
                        onConfirmAction = { app, action -> pendingAppAction = app to action },
                        onRequestUninstall = { app -> pendingUninstallApp = app }
                    )
                    "docker" -> ContainersTab(
                        state = state,
                        onRefresh = { viewModel.refreshNow() },
                        onStart = { name -> viewModel.runDockerAction(name, "start") },
                        onConfirmAction = { name, action -> pendingDockerAction = name to action },
                        onViewLogs = { name -> viewModel.loadContainerLogs(name) }
                    )
                }
            }
        }
    }

    if (showAddServerDialog) {
        ServerEditorDialog(
            initial = editingServer,
            testResult = state.testResult,
            isTesting = state.isTestingConnection,
            onDismiss = {
                showAddServerDialog = false
                viewModel.clearTestResult()
            },
            onTest = { viewModel.testConnection(it) },
            onSave = {
                viewModel.saveServer(it)
                showAddServerDialog = false
            },
            onDelete = editingServer?.let { target ->
                {
                    viewModel.deleteServer(target.id)
                    showAddServerDialog = false
                }
            }
        )
    }

    if (showManageServers) {
        ManageServersDialog(
            servers = state.servers,
            selectedId = state.selectedServerId,
            onDismiss = { showManageServers = false },
            onSelect = {
                viewModel.selectServer(it)
                showManageServers = false
            },
            onEdit = { srv ->
                showManageServers = false
                viewModel.clearTestResult()
                editingServer = srv
                showAddServerDialog = true
            },
            onAdd = {
                showManageServers = false
                viewModel.clearTestResult()
                editingServer = null
                showAddServerDialog = true
            }
        )
    }

    confirmAction?.let { action ->
        val (title, body, onConfirm) = when (action) {
            ConfirmAction.SPIN_DOWN_LOCAL -> Triple(
                "Spin Down Server HDDs?",
                "This sends an immediate SATA standby command to the monitored drives on ${state.selectedServer?.name ?: "this server"}. They will wake automatically when accessed.",
                { viewModel.spinDownLocalDrives() }
            )
            ConfirmAction.RUN_BACKUP -> Triple(
                "Run Backup Now?",
                "Triggers the configured backup service immediately. It will wake the target drive if sleeping and spin it back down when finished.",
                { viewModel.runBackupNow() }
            )
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = SurfaceElevated,
            title = { Text(title, color = TextPrimary) },
            text = { Text(body, color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmAction = null
                        onConfirm()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                ) {
                    Text("Confirm", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingDockerAction?.let { (name, action) ->
        val verb = action.replaceFirstChar { it.uppercase(Locale.US) }
        AlertDialog(
            onDismissRequest = { pendingDockerAction = null },
            containerColor = SurfaceElevated,
            title = { Text("$verb Container?", color = TextPrimary) },
            text = {
                Text(
                    "Are you sure you want to $action container \"$name\"?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDockerAction = null
                        viewModel.runDockerAction(name, action)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == "stop") StatusRed else AccentCyan
                    )
                ) {
                    Text(verb, color = ObsidianBg, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDockerAction = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingRemoteStandby?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemoteStandby = null },
            containerColor = SurfaceElevated,
            title = { Text("Spin Down ${target.name} HDD?", color = TextPrimary) },
            text = {
                Text(
                    "This flushes writes and puts ${target.name} (${target.disk.ifBlank { "HDD" }}) into standby mode.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRemoteStandby = null
                        viewModel.spinDownRemoteTarget(target.id.ifBlank { null })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                ) {
                    Text("Confirm", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoteStandby = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingPowerAction?.let { action ->
        PowerConfirmDialog(
            serverName = state.selectedServer?.name ?: "this server",
            action = action,
            onDismiss = { pendingPowerAction = null },
            onConfirm = {
                pendingPowerAction = null
                viewModel.runPowerAction(action)
            }
        )
    }

    pendingAppAction?.let { (app, action) ->
        val verb = action.replaceFirstChar { it.uppercase(Locale.US) }
        AlertDialog(
            onDismissRequest = { pendingAppAction = null },
            containerColor = SurfaceElevated,
            title = { Text("$verb ${app.displayName}?", color = TextPrimary) },
            text = {
                Text(
                    "Are you sure you want to $action ${app.type} \"${app.name}\"?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAppAction = null
                        viewModel.runAppAction(app, action)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == "stop") StatusRed else AccentCyan
                    )
                ) {
                    Text(verb, color = ObsidianBg, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAppAction = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingUninstallApp?.let { app ->
        UninstallConfirmDialog(
            appName = app.name,
            appType = app.type,
            onDismiss = { pendingUninstallApp = null },
            onConfirm = {
                pendingUninstallApp = null
                viewModel.runAppAction(app, "uninstall")
            }
        )
    }

    if (showSettingsDialog) {
        AlertSettingsDialog(
            initial = state.alertSettings,
            servers = state.servers,
            onDismiss = { showSettingsDialog = false },
            onSave = {
                showSettingsDialog = false
                viewModel.updateAlertSettings(it)
            },
            onOpenSetupGuide = {
                showSettingsDialog = false
                showSetupGuide = true
            },
            onOpenExportImport = {
                showSettingsDialog = false
                showExportImport = true
            }
        )
    }

    if (showSetupGuide) {
        SetupGuideDialog(onDismiss = { showSetupGuide = false })
    }

    if (showExportImport) {
        ExportImportDialog(
            onDismiss = { showExportImport = false },
            onExport = { includeTokens -> viewModel.exportServersJson(includeTokens) },
            onImport = { raw -> viewModel.importServersJson(raw) }
        )
    }

    state.containerLogsName?.let { cname ->
        ContainerLogsSheet(
            containerName = cname,
            logs = state.containerLogs,
            isLoading = state.isLoadingLogs,
            onRefresh = { viewModel.loadContainerLogs(cname) },
            onDismiss = { viewModel.clearContainerLogs() }
        )
    }

    state.systemLogsUnit?.let { unit ->
        ContainerLogsSheet(
            containerName = "$unit (journald)",
            logs = state.systemLogs,
            isLoading = state.isLoadingSystemLogs,
            onRefresh = { viewModel.loadSystemLogs(unit) },
            onDismiss = { viewModel.clearSystemLogs() }
        )
    }
}

private enum class ConfirmAction { SPIN_DOWN_LOCAL, RUN_BACKUP }

@Composable
private fun EmptyOnboarding(
    modifier: Modifier = Modifier,
    onAddServer: () -> Unit,
    onOpenSetupGuide: () -> Unit
) {
    Column(
        modifier = modifier.padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text("◉", fontSize = 36.sp, color = AccentCyan)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Welcome to ServerPulse",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Monitor CPU, RAM, thermals, GPU, disk standby states, remote NAS health, and backups — across any server running the ServerPulse agent.",
            fontSize = 14.sp,
            color = TextSecondary
        )
        Spacer(Modifier.height(20.dp))
        SectionCard(modifier = Modifier.fillMaxWidth()) {
            Text("Quick Setup", fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            Text("1. Run server.py on your Linux server (default port 8787).", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text("2. Copy the bearer token from config.json.", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text("3. Add your Tailscale or LAN URL below.", color = TextSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onAddServer,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("+ Add Your First Server", color = ObsidianBg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onOpenSetupGuide) {
            Text("Agent Setup Guide / Installer Command", color = AccentCyan, fontSize = 13.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewTab(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSpinDownDrives: () -> Unit,
    onRetry: () -> Unit,
    onEditServer: () -> Unit,
    onPowerAction: (String) -> Unit
) {
    val status = state.status
    PullToRefreshBox(
        isRefreshing = state.isLoading && status != null,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        if (state.error != null) {
            item {
                ErrorBanner(
                    error = state.error,
                    onRetry = onRetry,
                    onEdit = onEditServer
                )
            }
        }

        if (status == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(color = AccentCyan)
                    } else {
                        Text(
                            "No data yet. Tap ↻ to connect.",
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
            return@LazyColumn
        }

        item { HostHeaderCard(status, state.lastUpdatedMs) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    title = "CPU",
                    value = String.format(Locale.US, "%.1f%%", status.cpuPercent),
                    subtitle = "Load ${status.loadAvg.joinToString(" · ") { String.format(Locale.US, "%.2f", it) }}",
                    progress = (status.cpuPercent / 100.0).toFloat(),
                    accent = usageColor(status.cpuPercent),
                    sparkline = state.history.map { it.cpuPercent.toFloat() },
                    sparklineMax = 100f
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    title = "Memory",
                    value = String.format(Locale.US, "%.1f%%", status.memory.usedPercent),
                    subtitle = "${formatBytes(status.memory.usedBytes)} / ${formatBytes(status.memory.totalBytes)}",
                    progress = (status.memory.usedPercent / 100.0).toFloat(),
                    accent = usageColor(status.memory.usedPercent),
                    sparkline = state.history.map { it.ramPercent.toFloat() },
                    sparklineMax = 100f
                )
            }
        }

        if (status.thermals.isNotEmpty()) {
            item {
                ThermalsCard(
                    thermals = status.thermals,
                    tempHistory = state.history.mapNotNull { it.maxTempC?.toFloat() }
                )
            }
        }

        status.gpu?.let { gpu ->
            item { GpuCard(gpu) }
        }

        if (status.filesystems.isNotEmpty()) {
            item { FilesystemsCard(status.filesystems) }
        }

        if (status.drives.isNotEmpty()) {
            item {
                DrivesCard(
                    drives = status.drives,
                    isActionRunning = state.isActionRunning,
                    onSpinDown = onSpinDownDrives
                )
            }
        }

        if (state.quickLinks.isNotEmpty()) {
            item { QuickLinksCard(state.quickLinks) }
        }

        if (status.capabilities.power) {
            item {
                PowerActionsCard(
                    isActionRunning = state.isActionRunning,
                    onReboot = { onPowerAction("reboot") },
                    onShutdown = { onPowerAction("shutdown") }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteAndBackupTab(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSpinDownRemote: (RemoteNasStatus) -> Unit,
    onRunBackup: () -> Unit,
    onViewSystemLog: (String) -> Unit
) {
    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        val enabledRemotes = state.remoteTargets.filter { it.enabled }
        val backup = state.backup
        val logUnits = state.status?.capabilities?.logUnits.orEmpty()

        items(enabledRemotes, key = { it.id.ifBlank { it.name } }) { remote ->
            RemoteNasCard(
                remote = remote,
                isActionRunning = state.isActionRunning,
                onSpinDown = { onSpinDownRemote(remote) }
            )
        }

        if (backup?.enabled == true) {
            item {
                BackupCard(
                    backup = backup,
                    isActionRunning = state.isActionRunning,
                    onRunNow = onRunBackup
                )
            }
        }

        if (logUnits.isNotEmpty()) {
            item {
                SystemLogsCard(
                    units = logUnits,
                    onOpenUnit = onViewSystemLog
                )
            }
        }

        if (enabledRemotes.isEmpty() && backup?.enabled != true && logUnits.isEmpty()) {
            item {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Not Configured", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "This server does not have remote_nas, backup, or system logs enabled in config.json.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HostHeaderCard(status: ServerStatus, lastUpdatedMs: Long) {
    val updatedAgo = rememberUpdatedAgo(lastUpdatedMs)
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(status.hostname.ifBlank { status.serverName }, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                val sub = buildList {
                    add("Uptime ${formatUptime(status.uptimeSeconds)}")
                    if (updatedAgo != null) add(updatedAgo)
                }.joinToString(" · ")
                Text(sub, color = TextSecondary, fontSize = 12.sp)
            }
            StatusPill(text = "ONLINE", color = StatusGreen)
        }
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    progress: Float,
    accent: Color,
    sparkline: List<Float> = emptyList(),
    sparklineMax: Float = 100f
) {
    SectionCard(modifier = modifier) {
        Text(title, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(value, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (sparkline.size >= 2) {
            SparklineChart(
                values = sparkline,
                color = accent,
                fixedMax = sparklineMax,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
            Spacer(Modifier.height(6.dp))
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = accent,
            trackColor = SurfaceElevated
        )
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ThermalsCard(
    thermals: List<ThermalInfo>,
    tempHistory: List<Float> = emptyList()
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Thermals", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
            if (tempHistory.size >= 2) {
                Text("Peak trend", color = TextSecondary, fontSize = 10.sp)
            }
        }
        if (tempHistory.size >= 2) {
            Spacer(Modifier.height(8.dp))
            SparklineChart(
                values = tempHistory,
                color = tempColor(tempHistory.last().toDouble()),
                fixedMax = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            thermals.forEach { t ->
                val color = tempColor(t.tempC)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(t.name, color = TextSecondary, fontSize = 11.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            String.format(Locale.US, "%.0f°C", t.tempC),
                            color = color,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GpuCard(gpu: GpuInfo) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                gpu.name.removePrefix("NVIDIA GeForce "),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            gpu.tempC?.let { temp ->
                Text(
                    String.format(Locale.US, "%.0f°C", temp),
                    color = tempColor(temp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SmallStat("Util", gpu.utilPercent?.let { "${it.toInt()}%" } ?: "—")
            SmallStat("Fan", gpu.fanPercent?.let { "${it.toInt()}%" } ?: "—")
            SmallStat("Power", gpu.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: "—")
            SmallStat(
                "VRAM",
                if (gpu.memUsedMiB != null && gpu.memTotalMiB != null) {
                    "${gpu.memUsedMiB.toInt()}/${gpu.memTotalMiB.toInt()}M"
                } else "—"
            )
        }
        if (gpu.memUsedMiB != null && gpu.memTotalMiB != null && gpu.memTotalMiB > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (gpu.memUsedMiB / gpu.memTotalMiB).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = AccentCyan,
                trackColor = SurfaceElevated
            )
        }
    }
}

@Composable
private fun FilesystemsCard(filesystems: List<FilesystemInfo>) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("Storage", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
        Spacer(Modifier.height(10.dp))
        filesystems.forEachIndexed { idx, fs ->
            if (idx > 0) Spacer(Modifier.height(10.dp))
            FilesystemRow(fs)
        }
    }
}

@Composable
private fun FilesystemRow(fs: FilesystemInfo) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (fs.cached) "${fs.path} (cached)" else fs.path,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                "${formatBytes(fs.freeBytes)} free",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (fs.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = usageColor(fs.usedPercent),
            trackColor = SurfaceElevated
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "${formatBytes(fs.usedBytes)} / ${formatBytes(fs.totalBytes)} (${String.format(Locale.US, "%.1f%%", fs.usedPercent)})",
            color = TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun DrivesCard(
    drives: List<DriveInfo>,
    isActionRunning: Boolean,
    onSpinDown: () -> Unit
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Drives", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
            OutlinedButton(
                onClick = onSpinDown,
                enabled = !isActionRunning,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Spin Down", color = AccentCyan, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        drives.forEachIndexed { idx, d ->
            if (idx > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(d.label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    if (d.model.isNotBlank()) {
                        Text(d.model, color = TextSecondary, fontSize = 11.sp)
                    }
                }
                DriveStatePill(d.state)
            }
        }
    }
}

@Composable
private fun RemoteNasCard(
    remote: RemoteNasStatus,
    isActionRunning: Boolean,
    onSpinDown: () -> Unit
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(remote.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                if (remote.host.isNotBlank()) {
                    Text(
                        "${remote.host} · Uptime ${formatUptime(remote.uptimeSeconds)}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            StatusPill(
                text = if (remote.online) "ONLINE" else "OFFLINE",
                color = if (remote.online) StatusGreen else StatusRed
            )
        }

        if (!remote.online) {
            Spacer(Modifier.height(10.dp))
            Text("Could not reach remote NAS over SSH.", color = TextSecondary, fontSize = 13.sp)
            return@SectionCard
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SmallStat("SoC", remote.socTempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "—")
            SmallStat("Board", remote.boardTempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "—")
            SmallStat("hd-idle", remote.hdIdle.uppercase(Locale.US))
            Column(horizontalAlignment = Alignment.End) {
                Text("HDD", color = TextSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(2.dp))
                DriveStatePill(remote.diskState)
            }
        }

        remote.filesystem?.let { fs ->
            Spacer(Modifier.height(12.dp))
            FilesystemRow(fs)
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSpinDown,
            enabled = !isActionRunning,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, BorderSubtle),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                if (isActionRunning) "Working…" else "Spin Down Remote HDD",
                color = AccentCyan,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun BackupCard(
    backup: BackupStatus,
    isActionRunning: Boolean,
    onRunNow: () -> Unit
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automated Backup", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                if (backup.service.isNotBlank()) {
                    Text(backup.service, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val running = backup.state == "activating" || backup.state == "active"
            val pillColor = when {
                running -> StatusAmber
                backup.result == "success" -> StatusGreen
                backup.result.isNotBlank() && backup.result != "success" -> StatusRed
                else -> StatusSlate
            }
            StatusPill(
                text = if (running) "RUNNING" else (backup.result.ifBlank { backup.state }).uppercase(Locale.US),
                color = pillColor
            )
        }

        Spacer(Modifier.height(12.dp))
        if (backup.nextRun.isNotBlank()) {
            InfoRow("Next run", backup.nextRun)
        }
        if (backup.lastRun.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            InfoRow("Last trigger", backup.lastRun)
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRunNow,
            enabled = !isActionRunning && backup.state != "activating",
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                if (backup.state == "activating") "Backup Running…" else "Run Backup Now",
                color = ObsidianBg,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (backup.logTail.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text("Recent Log", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp, max = 260.dp),
                shape = RoundedCornerShape(8.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Text(
                    text = backup.logTail.trim(),
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    color = TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    error: String,
    onRetry: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = StatusRed.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Connection Issue", color = StatusRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text(error, color = TextPrimary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Retry", color = AccentCyan)
                }
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Edit Server", color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun ServerEditorDialog(
    initial: ServerProfile?,
    testResult: ConnectionTestResult?,
    isTesting: Boolean,
    onDismiss: () -> Unit,
    onTest: (ServerProfile) -> Unit,
    onSave: (ServerProfile) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var primaryUrl by remember { mutableStateOf(initial?.primaryUrl ?: "") }
    var fallbackUrl by remember { mutableStateOf(initial?.fallbackUrl ?: "") }
    var token by remember { mutableStateOf(initial?.token ?: "") }
    var showToken by remember { mutableStateOf(false) }
    var pairingInput by remember { mutableStateOf("") }
    var showPairingField by remember { mutableStateOf(false) }
    var pairingError by remember { mutableStateOf<String?>(null) }

    fun applyPairingLink(raw: String) {
        when (val res = PairingUriParser.parse(raw)) {
            is PairingParseResult.Success -> {
                name = res.link.name
                primaryUrl = res.link.primaryUrl
                fallbackUrl = res.link.fallbackUrl
                token = res.link.token
                pairingError = null
                pairingInput = ""
                showPairingField = false
            }
            is PairingParseResult.Error -> {
                pairingError = res.message
            }
        }
    }

    val draft = ServerProfile(
        id = initial?.id ?: UUID.randomUUID().toString(),
        name = name.trim().ifBlank { "My Server" },
        primaryUrl = primaryUrl,
        fallbackUrl = fallbackUrl,
        token = token
    )
    val canSave = primaryUrl.isNotBlank() && token.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                if (initial == null) "Add Server" else "Edit Server",
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (clip.startsWith("serverpulse://", ignoreCase = true)) {
                                    applyPairingLink(clip)
                                } else {
                                    showPairingField = true
                                    pairingInput = clip
                                    pairingError = if (clip.isBlank()) {
                                        "Clipboard is empty. Paste a serverpulse://add?... link below."
                                    } else {
                                        "Clipboard does not contain a serverpulse:// pairing link."
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f))
                        ) {
                            Text("Paste Pairing Link", color = AccentCyan, fontSize = 12.sp)
                        }
                    }
                    if (showPairingField) {
                        OutlinedTextField(
                            value = pairingInput,
                            onValueChange = {
                                pairingInput = it
                                pairingError = null
                            },
                            label = { Text("Pairing URI") },
                            placeholder = { Text("serverpulse://add?name=...&primary=...&token=...") },
                            singleLine = true,
                            isError = pairingError != null,
                            trailingIcon = {
                                TextButton(onClick = { applyPairingLink(pairingInput) }) {
                                    Text("Apply", fontSize = 11.sp, color = AccentCyan)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    pairingError?.let { err ->
                        Text(err, color = StatusRed, fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    placeholder = { Text("e.g. Home NAS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = primaryUrl,
                    onValueChange = { primaryUrl = it },
                    label = { Text("Primary URL") },
                    placeholder = { Text("http://100.x.x.x:8787") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fallbackUrl,
                    onValueChange = { fallbackUrl = it },
                    label = { Text("Fallback URL (optional)") },
                    placeholder = { Text("http://192.168.0.x:8787") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Bearer Token") },
                    placeholder = { Text("From config.json") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showToken = !showToken }) {
                            Text(if (showToken) "Hide" else "Show", fontSize = 11.sp, color = AccentCyan)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onTest(draft) },
                        enabled = canSave && !isTesting,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(if (isTesting) "Testing…" else "Test Connection", color = AccentCyan, fontSize = 12.sp)
                    }
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) {
                            Text("Delete", color = StatusRed, fontSize = 12.sp)
                        }
                    }
                }
                testResult?.let { res ->
                    Text(
                        text = res.message,
                        color = if (res.ok) StatusGreen else StatusRed,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                enabled = canSave,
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
private fun ManageServersDialog(
    servers: List<ServerProfile>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onEdit: (ServerProfile) -> Unit,
    onAdd: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Saved Servers", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                servers.forEach { srv ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(srv.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (srv.id == selectedId) AccentCyan else BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(srv.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(srv.primaryUrl, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { onEdit(srv) }) {
                                Text("Edit", color = AccentCyan, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAdd,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) {
                Text("+ Add Server", color = ObsidianBg, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SparklineChart(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    fixedMax: Float? = null
) {
    if (values.size < 2) return
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minVal = if (fixedMax != null) 0f else (values.minOrNull() ?: 0f) - 2f
        val maxVal = fixedMax ?: ((values.maxOrNull() ?: 100f) + 2f)
        val span = (maxVal - minVal).coerceAtLeast(1f)
        val stepX = w / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = ((v - minVal) / span).coerceIn(0f, 1f)
            val y = h - (normalized * (h - 4f)) - 2f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((values.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.28f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = color,
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun StatusPill(text: String, color: Color) {
    FilterChip(
        selected = false,
        onClick = {},
        enabled = false,
        label = { Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color) },
        colors = FilterChipDefaults.filterChipColors(
            disabledContainerColor = color.copy(alpha = 0.14f),
            disabledLabelColor = color
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = false,
            selected = false,
            disabledBorderColor = color.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(50)
    )
}

@Composable
private fun DriveStatePill(state: String) {
    val (label, color) = when (state.lowercase(Locale.US)) {
        "standby", "sleep" -> "STANDBY" to StatusGreen
        "active", "active/idle" -> "ACTIVE" to StatusAmber
        "missing" -> "MISSING" to StatusRed
        else -> state.uppercase(Locale.US) to StatusSlate
    }
    StatusPill(text = label, color = color)
}

@Composable
private fun SmallStat(label: String, value: String) {
    Column {
        Text(label, color = TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private fun usageColor(percent: Double): Color = when {
    percent >= 88.0 -> StatusRed
    percent >= 70.0 -> StatusAmber
    else -> AccentCyan
}

private fun tempColor(tempC: Double): Color = when {
    tempC >= 75.0 -> StatusRed
    tempC >= 60.0 -> StatusAmber
    else -> StatusGreen
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var idx = 0
    while (v >= 1024.0 && idx < units.lastIndex) {
        v /= 1024.0
        idx++
    }
    return String.format(Locale.US, "%.1f %s", v, units[idx])
}

private fun formatUptime(seconds: Long): String {
    if (seconds <= 0) return "0m"
    val d = seconds / 86400
    val h = (seconds % 86400) / 3600
    val m = (seconds % 3600) / 60
    return buildString {
        if (d > 0) append("${d}d ")
        if (h > 0 || d > 0) append("${h}h ")
        append("${m}m")
    }.trim()
}

@Composable
private fun rememberUpdatedAgo(lastUpdatedMs: Long): String? {
    if (lastUpdatedMs <= 0L) return null
    var nowMs by remember(lastUpdatedMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastUpdatedMs) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val elapsedSec = ((nowMs - lastUpdatedMs) / 1_000L).coerceAtLeast(0L)
    return when {
        elapsedSec < 60L -> "Updated ${elapsedSec}s ago"
        elapsedSec < 3_600L -> "Updated ${elapsedSec / 60L}m ago"
        else -> "Updated ${elapsedSec / 3_600L}h ago"
    }
}

@Composable
private fun QuickLinksCard(links: List<QuickLink>) {
    val context = LocalContext.current
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("Quick Links", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            links.forEach { link ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.clickable {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, link.url.toUri())
                            context.startActivity(intent)
                        }
                    }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(link.name, color = AccentCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(link.category, color = TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContainersTab(
    state: MainUiState,
    onRefresh: () -> Unit,
    onStart: (String) -> Unit,
    onConfirmAction: (String, String) -> Unit,
    onViewLogs: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Running, 2=Stopped

    val filtered = remember(state.containers, query, filter) {
        val q = query.trim().lowercase(Locale.US)
        state.containers.filter { c ->
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase(Locale.US).contains(q) ||
                c.image.lowercase(Locale.US).contains(q)
            val isRunning = c.state.equals("running", ignoreCase = true)
            val matchesFilter = when (filter) {
                1 -> isRunning
                2 -> !isRunning
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }
    val running = filtered.filter { it.state.equals("running", ignoreCase = true) }
    val stopped = filtered.filterNot { it.state.equals("running", ignoreCase = true) }

    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search containers…", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Running", "Stopped").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = filter == idx,
                            onClick = { filter = idx },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    SectionCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (state.containers.isEmpty()) "No Docker containers found." else "No containers match your filter.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                if (running.isNotEmpty()) {
                    item {
                        Text(
                            "RUNNING (${running.size})",
                            color = StatusGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(running, key = { "run_${it.name}" }) { c ->
                        ContainerCard(
                            container = c,
                            isActionRunning = state.isActionRunning,
                            onStart = { onStart(c.name) },
                            onStop = { onConfirmAction(c.name, "stop") },
                            onRestart = { onConfirmAction(c.name, "restart") },
                            onLogs = { onViewLogs(c.name) }
                        )
                    }
                }
                if (stopped.isNotEmpty()) {
                    item {
                        Text(
                            "STOPPED (${stopped.size})",
                            color = StatusSlate,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(stopped, key = { "stop_${it.name}" }) { c ->
                        ContainerCard(
                            container = c,
                            isActionRunning = state.isActionRunning,
                            onStart = { onStart(c.name) },
                            onStop = { onConfirmAction(c.name, "stop") },
                            onRestart = { onConfirmAction(c.name, "restart") },
                            onLogs = { onViewLogs(c.name) }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ContainerCard(
    container: DockerContainer,
    isActionRunning: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onLogs: () -> Unit
) {
    val isRunning = container.state.equals("running", ignoreCase = true)
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    container.name,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    container.image,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            val pillText = container.health.ifBlank { container.state }.uppercase(Locale.US)
            val pillColor = when {
                container.health == "unhealthy" -> StatusRed
                container.health == "healthy" || isRunning -> StatusGreen
                else -> StatusSlate
            }
            StatusPill(text = pillText, color = pillColor)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            buildList {
                if (container.status.isNotBlank()) add(container.status)
                if (isRunning && container.cpuPercent > 0.0) {
                    add(String.format(Locale.US, "CPU %.1f%%", container.cpuPercent))
                }
                if (isRunning && container.memUsage.isNotBlank()) add(container.memUsage)
            }.joinToString(" · "),
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isRunning) {
                OutlinedButton(
                    onClick = onRestart,
                    enabled = !isActionRunning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, BorderSubtle)
                ) {
                    Text("Restart", color = AccentCyan, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onStop,
                    enabled = !isActionRunning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f))
                ) {
                    Text("Stop", color = StatusRed, fontSize = 12.sp)
                }
            } else {
                OutlinedButton(
                    onClick = onStart,
                    enabled = !isActionRunning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.5f))
                ) {
                    Text("Start", color = StatusGreen, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onLogs) {
                Text("Logs", color = AccentCyan, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContainerLogsSheet(
    containerName: String,
    logs: String,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    LaunchedEffect(logs) {
        if (logs.isNotEmpty()) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$containerName logs",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("container-logs", logs))
                }) {
                    Text("Copy", color = AccentCyan, fontSize = 12.sp)
                }
                TextButton(onClick = onRefresh, enabled = !isLoading) {
                    Text(if (isLoading) "…" else "Refresh", color = AccentCyan, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 440.dp),
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                if (isLoading && logs.isBlank()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentCyan)
                    }
                } else {
                    Text(
                        text = logs.ifBlank { "(no log output)" },
                        modifier = Modifier
                            .verticalScroll(scrollState)
                            .padding(12.dp),
                        color = TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerActionsCard(
    isActionRunning: Boolean,
    onReboot: () -> Unit,
    onShutdown: () -> Unit
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("Power Actions", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Enabled explicitly in server config.json. Confirmation required.",
            color = TextSecondary,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onReboot,
                enabled = !isActionRunning,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.6f))
            ) {
                Text("Reboot", color = StatusAmber, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onShutdown,
                enabled = !isActionRunning,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.6f))
            ) {
                Text("Shutdown", color = StatusRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SystemLogsCard(
    units: List<String>,
    onOpenUnit: (String) -> Unit
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("System & Spin-Up Logs", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Inspect allowlisted systemd unit logs (including hd-idle disk wake events).",
            color = TextSecondary,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            units.forEach { unit ->
                OutlinedButton(
                    onClick = { onOpenUnit(unit) },
                    border = BorderStroke(1.dp, BorderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(unit, color = AccentCyan, fontSize = 12.sp)
                }
            }
        }
    }
}
