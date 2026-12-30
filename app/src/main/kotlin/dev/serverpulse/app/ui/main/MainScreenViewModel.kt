package dev.serverpulse.app.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.serverpulse.app.data.AlertSettings
import dev.serverpulse.app.data.AlertSettingsStore
import dev.serverpulse.app.data.BackupStatus
import dev.serverpulse.app.data.ConnectionTestResult
import dev.serverpulse.app.data.DockerContainer
import dev.serverpulse.app.data.HistorySample
import dev.serverpulse.app.data.QuickLink
import dev.serverpulse.app.data.RemoteNasStatus
import dev.serverpulse.app.data.ServerApp
import dev.serverpulse.app.data.ServerProfile
import dev.serverpulse.app.data.ServerRepository
import dev.serverpulse.app.data.ServerStatus
import dev.serverpulse.app.widget.ServerPulseWidgetProvider
import dev.serverpulse.app.worker.HealthCheckWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.URLEncoder

data class MainUiState(
    val servers: List<ServerProfile> = emptyList(),
    val selectedServerId: String? = null,
    val status: ServerStatus? = null,
    val remoteTargets: List<RemoteNasStatus> = emptyList(),
    val backup: BackupStatus? = null,
    val containers: List<DockerContainer> = emptyList(),
    val apps: List<ServerApp> = emptyList(),
    val appsAllowStartStop: Boolean = false,
    val appsAllowUninstall: Boolean = false,
    val quickLinks: List<QuickLink> = emptyList(),
    val history: List<HistorySample> = emptyList(),
    val containerLogsName: String? = null,
    val containerLogs: String = "",
    val isLoadingLogs: Boolean = false,
    val systemLogsUnit: String? = null,
    val systemLogs: String = "",
    val isLoadingSystemLogs: Boolean = false,
    val alertSettings: AlertSettings = AlertSettings(),
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val autoRefresh: Boolean = true,
    val error: String? = null,
    val message: String? = null,
    val lastUpdatedMs: Long = 0L,
    val testResult: ConnectionTestResult? = null,
    val isTestingConnection: Boolean = false
) {
    val selectedServer: ServerProfile?
        get() = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()
}

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ServerRepository(application.applicationContext)
    private val alertStore = AlertSettingsStore(application.applicationContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var refreshLoopJob: Job? = null

    init {
        val saved = repo.loadServers()
        val savedId = repo.loadSelectedServerId()
        val selected = saved.firstOrNull { it.id == savedId }?.id ?: saved.firstOrNull()?.id
        val alerts = alertStore.load()
        _uiState.update {
            it.copy(
                servers = saved,
                selectedServerId = selected,
                alertSettings = alerts
            )
        }
        if (selected != null) {
            refreshNow()
        }
        startAutoRefreshLoop()
    }

    private fun startAutoRefreshLoop() {
        refreshLoopJob?.cancel()
        refreshLoopJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000L)
                val state = _uiState.value
                if (state.autoRefresh && state.selectedServer != null && !state.isLoading) {
                    refreshInternal(showSpinner = false)
                }
            }
        }
    }

    fun toggleAutoRefresh() {
        _uiState.update { it.copy(autoRefresh = !it.autoRefresh) }
    }

    fun updateAlertSettings(settings: AlertSettings) {
        alertStore.save(settings)
        HealthCheckWorker.schedule(getApplication(), settings.intervalMinutes)
        _uiState.update {
            it.copy(
                alertSettings = settings,
                message = if (settings.intervalMinutes > 0) {
                    "Background alerts every ${settings.intervalMinutes}m"
                } else {
                    "Background alerts turned off"
                }
            )
        }
    }

    fun selectServer(id: String) {
        if (_uiState.value.selectedServerId == id) return
        repo.saveSelectedServerId(id)
        _uiState.update {
            it.copy(
                selectedServerId = id,
                status = null,
                remoteTargets = emptyList(),
                backup = null,
                containers = emptyList(),
                apps = emptyList(),
                appsAllowStartStop = false,
                appsAllowUninstall = false,
                quickLinks = emptyList(),
                history = emptyList(),
                containerLogsName = null,
                containerLogs = "",
                systemLogsUnit = null,
                systemLogs = "",
                error = null
            )
        }
        refreshNow()
    }

    fun saveServer(profile: ServerProfile) {
        val current = _uiState.value.servers
        val exists = current.any { it.id == profile.id }
        val normalized = profile.copy(
            name = profile.name.trim(),
            primaryUrl = ServerRepository.normalizeUrl(profile.primaryUrl),
            fallbackUrl = ServerRepository.normalizeUrl(profile.fallbackUrl),
            token = profile.token.trim()
        )
        val updated = if (exists) {
            current.map { if (it.id == normalized.id) normalized else it }
        } else {
            current + normalized
        }
        repo.saveServers(updated)
        repo.saveSelectedServerId(normalized.id)
        _uiState.update {
            it.copy(
                servers = updated,
                selectedServerId = normalized.id,
                error = null,
                testResult = null,
                message = if (exists) "Updated ${normalized.name}" else "Added ${normalized.name}"
            )
        }
        refreshNow()
    }

    fun deleteServer(id: String) {
        val updated = _uiState.value.servers.filterNot { it.id == id }
        val nextId = if (_uiState.value.selectedServerId == id) {
            updated.firstOrNull()?.id
        } else {
            _uiState.value.selectedServerId
        }
        repo.saveServers(updated)
        repo.saveSelectedServerId(nextId)
        _uiState.update {
            it.copy(
                servers = updated,
                selectedServerId = nextId,
                status = if (nextId == null) null else it.status,
                remoteTargets = if (nextId == null) emptyList() else it.remoteTargets,
                backup = if (nextId == null) null else it.backup,
                error = null,
                message = "Server removed"
            )
        }
        if (nextId != null) refreshNow()
    }

    fun exportServersJson(includeTokens: Boolean): String =
        ServerRepository.exportServersJson(_uiState.value.servers, includeTokens)

    fun importServersJson(rawJson: String): String? {
        val res = ServerRepository.importServersJson(rawJson)
        val imported = res.getOrElse { return "Invalid JSON: ${it.message}" }
        if (imported.isEmpty()) return "No valid servers found in JSON."
        val merged = _uiState.value.servers + imported
        repo.saveServers(merged)
        val nextSelected = _uiState.value.selectedServerId ?: imported.first().id
        repo.saveSelectedServerId(nextSelected)
        _uiState.update {
            it.copy(
                servers = merged,
                selectedServerId = nextSelected,
                message = "Imported ${imported.size} server(s)"
            )
        }
        refreshNow()
        return null
    }

    fun testConnection(profile: ServerProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, testResult = null) }
            val result = repo.testConnection(profile)
            _uiState.update { it.copy(isTestingConnection = false, testResult = result) }
        }
    }

    fun clearTestResult() {
        _uiState.update { it.copy(testResult = null) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refreshNow() {
        viewModelScope.launch { refreshInternal(showSpinner = true) }
    }

    private suspend fun refreshInternal(showSpinner: Boolean) {
        val profile = _uiState.value.selectedServer ?: return
        if (showSpinner) _uiState.update { it.copy(isLoading = true) }

        val statusDeferred = viewModelScope.async { runCatching { repo.fetchStatus(profile) } }
        val remoteDeferred = viewModelScope.async { runCatching { repo.fetchRemoteTargets(profile) } }
        val backupDeferred = viewModelScope.async { runCatching { repo.fetchBackup(profile) } }
        val linksDeferred = viewModelScope.async { runCatching { repo.fetchQuickLinks(profile) } }
        val historyDeferred = viewModelScope.async { runCatching { repo.fetchHistory(profile) } }

        val statusRes = statusDeferred.await()
        val remoteRes = remoteDeferred.await()
        val backupRes = backupDeferred.await()
        val linksRes = linksDeferred.await()
        val historyRes = historyDeferred.await()

        val dockerEnabled = statusRes.getOrNull()?.capabilities?.docker == true
        val containersRes = if (dockerEnabled) {
            runCatching { repo.fetchDockerContainers(profile) }
        } else {
            null
        }
        val appsEnabled = statusRes.getOrNull()?.capabilities?.apps == true
        val appsRes = if (appsEnabled) {
            runCatching { repo.fetchApps(profile) }
        } else {
            null
        }

        val status = statusRes.getOrNull()
        if (status != null) {
            val hddState = when {
                status.drives.isEmpty() -> "n/a"
                status.drives.all { it.state.equals("standby", true) || it.state.equals("sleep", true) } -> "standby"
                status.drives.any { it.state.equals("active", true) || it.state.equals("active/idle", true) } -> "active"
                else -> status.drives.first().state
            }
            alertStore.saveWidgetSnapshot(
                serverName = profile.name,
                online = true,
                cpuPercent = status.cpuPercent,
                ramPercent = status.memory.usedPercent,
                standbyState = hddState
            )
            ServerPulseWidgetProvider.refreshAll(getApplication())
        }

        _uiState.update { prev ->
            if (prev.selectedServerId != profile.id) return@update prev
            val appsTuple = appsRes?.getOrNull()
            prev.copy(
                isLoading = false,
                status = status ?: prev.status,
                remoteTargets = remoteRes.getOrNull() ?: prev.remoteTargets,
                backup = backupRes.getOrNull() ?: prev.backup,
                quickLinks = linksRes.getOrNull() ?: prev.quickLinks,
                history = historyRes.getOrNull() ?: prev.history,
                containers = when {
                    containersRes != null -> containersRes.getOrNull() ?: prev.containers
                    statusRes.isSuccess -> emptyList()
                    else -> prev.containers
                },
                apps = when {
                    appsTuple != null -> appsTuple.third
                    statusRes.isSuccess -> emptyList()
                    else -> prev.apps
                },
                appsAllowStartStop = appsTuple?.first ?: prev.appsAllowStartStop,
                appsAllowUninstall = appsTuple?.second ?: prev.appsAllowUninstall,
                error = statusRes.exceptionOrNull()?.message,
                lastUpdatedMs = if (statusRes.isSuccess) System.currentTimeMillis() else prev.lastUpdatedMs
            )
        }
    }

    fun spinDownLocalDrives() = runAction("/api/nas/standby", "Standby sent to server HDDs")

    fun spinDownRemoteTarget(targetId: String?) {
        val path = if (targetId.isNullOrBlank()) {
            "/api/remote/standby"
        } else {
            "/api/remote/${URLEncoder.encode(targetId, "UTF-8")}/standby"
        }
        runAction(path, "Standby sent to remote NAS HDD")
    }

    fun runBackupNow() = runAction("/api/backup/run", "Backup job started")

    fun runPowerAction(action: String) {
        val profile = _uiState.value.selectedServer ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            val result = runCatching { repo.postPowerAction(profile, action) }
                .getOrElse { e ->
                    _uiState.update {
                        it.copy(isActionRunning = false, message = e.message ?: "Power action failed")
                    }
                    return@launch
                }
            _uiState.update {
                it.copy(
                    isActionRunning = false,
                    message = if (result.ok) result.message else "Error: ${result.message}"
                )
            }
        }
    }

    fun runDockerAction(name: String, action: String) {
        val profile = _uiState.value.selectedServer ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            val result = runCatching { repo.postDockerAction(profile, name, action) }
                .getOrElse { e ->
                    _uiState.update {
                        it.copy(isActionRunning = false, message = e.message ?: "Action failed")
                    }
                    return@launch
                }
            _uiState.update {
                it.copy(
                    isActionRunning = false,
                    message = if (result.ok) {
                        result.message.ifBlank { "${action.replaceFirstChar { c -> c.uppercase() }}ed $name" }
                    } else {
                        "Error: ${result.message}"
                    }
                )
            }
            delay(1_000L)
            refreshInternal(showSpinner = false)
        }
    }

    fun runAppAction(app: ServerApp, action: String) {
        val profile = _uiState.value.selectedServer ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            val result = runCatching { repo.postAppAction(profile, app.type, app.name, action) }
                .getOrElse { e ->
                    _uiState.update {
                        it.copy(isActionRunning = false, message = e.message ?: "Action failed")
                    }
                    return@launch
                }
            _uiState.update {
                it.copy(
                    isActionRunning = false,
                    message = if (result.ok) {
                        result.message.ifBlank { "${action.replaceFirstChar { c -> c.uppercase() }}ed ${app.displayName}" }
                    } else {
                        "Error: ${result.message}"
                    }
                )
            }
            delay(1_000L)
            refreshInternal(showSpinner = false)
        }
    }

    fun loadContainerLogs(name: String) {
        val profile = _uiState.value.selectedServer ?: return
        _uiState.update { it.copy(containerLogsName = name, isLoadingLogs = true) }
        viewModelScope.launch {
            val res = runCatching { repo.fetchDockerLogs(profile, name, lines = 120) }
            _uiState.update { prev ->
                if (prev.containerLogsName != name) return@update prev
                prev.copy(
                    isLoadingLogs = false,
                    containerLogs = res.getOrElse { "Failed to load logs: ${it.message}" }
                )
            }
        }
    }

    fun clearContainerLogs() {
        _uiState.update { it.copy(containerLogsName = null, containerLogs = "", isLoadingLogs = false) }
    }

    fun loadSystemLogs(unit: String) {
        val profile = _uiState.value.selectedServer ?: return
        _uiState.update { it.copy(systemLogsUnit = unit, isLoadingSystemLogs = true) }
        viewModelScope.launch {
            val res = runCatching { repo.fetchSystemLogs(profile, unit, lines = 100) }
            _uiState.update { prev ->
                if (prev.systemLogsUnit != unit) return@update prev
                prev.copy(
                    isLoadingSystemLogs = false,
                    systemLogs = res.getOrElse { "Failed to load logs: ${it.message}" }
                )
            }
        }
    }

    fun clearSystemLogs() {
        _uiState.update { it.copy(systemLogsUnit = null, systemLogs = "", isLoadingSystemLogs = false) }
    }

    private fun runAction(path: String, fallbackSuccess: String) {
        val profile = _uiState.value.selectedServer ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            val result = runCatching { repo.postAction(profile, path) }
                .getOrElse { e ->
                    _uiState.update {
                        it.copy(isActionRunning = false, message = e.message ?: "Action failed")
                    }
                    return@launch
                }
            _uiState.update {
                it.copy(
                    isActionRunning = false,
                    message = if (result.ok) {
                        result.message.ifBlank { fallbackSuccess }
                    } else {
                        "Error: ${result.message}"
                    }
                )
            }
            delay(1_200L)
            refreshInternal(showSpinner = false)
        }
    }
}
