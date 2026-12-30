package dev.serverpulse.app.data

import java.util.UUID

data class ServerProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val primaryUrl: String,
    val fallbackUrl: String = "",
    val token: String
)

data class MemoryInfo(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val usedPercent: Double,
    val swapTotalBytes: Long,
    val swapUsedBytes: Long
)

data class ThermalInfo(
    val name: String,
    val source: String,
    val tempC: Double
)

data class GpuInfo(
    val name: String,
    val tempC: Double?,
    val fanPercent: Double?,
    val utilPercent: Double?,
    val powerWatts: Double?,
    val memUsedMiB: Double?,
    val memTotalMiB: Double?
)

data class FilesystemInfo(
    val path: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val usedPercent: Double,
    val cached: Boolean = false
)

data class DriveInfo(
    val label: String,
    val device: String,
    val model: String,
    val state: String
)

data class Capabilities(
    val gpu: Boolean = false,
    val standby: Boolean = false,
    val backup: Boolean = false,
    val remoteNas: Boolean = false,
    val docker: Boolean = false,
    val links: Boolean = false,
    val power: Boolean = false,
    val systemLogs: Boolean = false,
    val logUnits: List<String> = emptyList(),
    val apps: Boolean = false,
    val appUninstall: Boolean = false
)

data class ServerApp(
    val id: String,
    val name: String,
    val displayName: String,
    val type: String, // "service" | "apt" | "snap"
    val state: String,
    val subState: String = "",
    val description: String = "",
    val canStartStop: Boolean = false,
    val canUninstall: Boolean = false,
    val isSystem: Boolean = false
)

data class DockerContainer(
    val name: String,
    val image: String,
    val state: String,
    val health: String = "",
    val status: String = "",
    val cpuPercent: Double = 0.0,
    val memUsage: String = "",
    val ports: String = ""
)

data class QuickLink(
    val name: String,
    val url: String,
    val category: String = "General"
)

data class HistorySample(
    val timestamp: Long,
    val cpuPercent: Double,
    val ramPercent: Double,
    val maxTempC: Double?
)

data class ServerStatus(
    val serverName: String,
    val hostname: String,
    val uptimeSeconds: Long,
    val loadAvg: List<Double>,
    val cpuPercent: Double,
    val memory: MemoryInfo,
    val thermals: List<ThermalInfo>,
    val gpu: GpuInfo?,
    val filesystems: List<FilesystemInfo>,
    val drives: List<DriveInfo>,
    val capabilities: Capabilities,
    val connectedVia: String = ""
)

data class RemoteNasStatus(
    val id: String = "",
    val enabled: Boolean,
    val online: Boolean = false,
    val name: String = "Remote NAS",
    val hostname: String = "",
    val host: String = "",
    val uptimeSeconds: Long = 0,
    val socTempC: Double? = null,
    val boardTempC: Double? = null,
    val hdIdle: String = "unknown",
    val disk: String = "",
    val diskState: String = "unknown",
    val filesystem: FilesystemInfo? = null
)

data class BackupStatus(
    val enabled: Boolean,
    val service: String = "",
    val state: String = "unknown",
    val result: String = "",
    val nextRun: String = "",
    val lastRun: String = "",
    val logTail: String = ""
)

data class ActionResult(
    val ok: Boolean,
    val message: String
)

data class ConnectionTestResult(
    val ok: Boolean,
    val message: String
)
