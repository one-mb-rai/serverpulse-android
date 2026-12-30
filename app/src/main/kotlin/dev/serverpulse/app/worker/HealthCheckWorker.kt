package dev.serverpulse.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.serverpulse.app.MainActivity
import dev.serverpulse.app.R
import dev.serverpulse.app.data.AlertSettingsStore
import dev.serverpulse.app.data.ServerRepository
import dev.serverpulse.app.widget.ServerPulseWidgetProvider
import java.util.Locale
import java.util.concurrent.TimeUnit

class HealthCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = ServerRepository(applicationContext)
        val alertStore = AlertSettingsStore(applicationContext)
        val settings = alertStore.load()
        val servers = repo.loadServers()
        if (servers.isEmpty()) return Result.success()

        val pinnedId = settings.pinnedServerId ?: repo.loadSelectedServerId()
        val targetServers = servers
        val now = System.currentTimeMillis()

        for (server in targetServers) {
            val statusRes = runCatching { repo.fetchStatus(server) }
            val isPinned = server.id == pinnedId || (pinnedId == null && server == servers.first())

            if (statusRes.isFailure) {
                val fails = alertStore.getConsecutiveFailures(server.id) + 1
                alertStore.setConsecutiveFailures(server.id, fails)
                if (isPinned) {
                    alertStore.saveWidgetSnapshot(server.name, false, null, null, "offline")
                    ServerPulseWidgetProvider.refreshAll(applicationContext)
                }
                if (fails >= 2 && shouldNotify(alertStore, "down_${server.id}", now)) {
                    postNotification(
                        id = ("down_" + server.id).hashCode(),
                        title = "${server.name} unreachable",
                        text = statusRes.exceptionOrNull()?.message
                            ?: "Server failed $fails consecutive health checks."
                    )
                    alertStore.setLastAlertTime("down_${server.id}", now)
                }
                continue
            }

            alertStore.setConsecutiveFailures(server.id, 0)
            val status = statusRes.getOrThrow()

            if (isPinned) {
                val hddState = when {
                    status.drives.isEmpty() -> "n/a"
                    status.drives.all { it.state.equals("standby", true) || it.state.equals("sleep", true) } -> "standby"
                    status.drives.any { it.state.equals("active", true) || it.state.equals("active/idle", true) } -> "active"
                    else -> status.drives.first().state
                }
                alertStore.saveWidgetSnapshot(
                    serverName = server.name,
                    online = true,
                    cpuPercent = status.cpuPercent,
                    ramPercent = status.memory.usedPercent,
                    standbyState = hddState
                )
                ServerPulseWidgetProvider.refreshAll(applicationContext)
            }

            // Temperature checks
            val hotThermal = status.thermals.firstOrNull { t ->
                val isHdd = t.name.contains("hdd", true) ||
                    t.name.contains("disk", true) ||
                    t.name.contains("drive", true) ||
                    t.source.contains("drivetemp", true)
                val threshold = if (isHdd) settings.hddTempThresholdC else settings.cpuTempThresholdC
                t.tempC >= threshold
            }
            if (hotThermal != null && shouldNotify(alertStore, "temp_${server.id}", now)) {
                postNotification(
                    id = ("temp_" + server.id).hashCode(),
                    title = "${server.name}: high temperature",
                    text = String.format(
                        Locale.US,
                        "%s reached %.0f°C",
                        hotThermal.name,
                        hotThermal.tempC
                    )
                )
                alertStore.setLastAlertTime("temp_${server.id}", now)
            }

            // Backup result check
            if (status.capabilities.backup) {
                val backupRes = runCatching { repo.fetchBackup(server) }.getOrNull()
                if (backupRes != null && backupRes.enabled) {
                    val badResult = backupRes.result.isNotBlank() &&
                        backupRes.result != "success" &&
                        backupRes.state != "activating" &&
                        backupRes.state != "active"
                    if (badResult && shouldNotify(alertStore, "backup_${server.id}", now)) {
                        postNotification(
                            id = ("backup_" + server.id).hashCode(),
                            title = "${server.name}: backup issue",
                            text = "Backup result: ${backupRes.result} (state: ${backupRes.state})"
                        )
                        alertStore.setLastAlertTime("backup_${server.id}", now)
                    }
                }
            }
        }
        return Result.success()
    }

    private fun shouldNotify(store: AlertSettingsStore, key: String, nowMs: Long): Boolean {
        val last = store.getLastAlertTime(key)
        return nowMs - last >= COOLDOWN_MS
    }

    private fun postNotification(id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            id,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        manager.notify(id, notif)
    }

    private fun ensureChannel(manager: NotificationManager) {
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Server Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when a server is unreachable, overheating, or fails a backup."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val WORK_NAME = "serverpulse_health_check"
        private const val CHANNEL_ID = "serverpulse_alerts"
        private const val COOLDOWN_MS = 60L * 60L * 1_000L // 1 hour per alert key

        fun schedule(context: Context, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context)
            if (intervalMinutes <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<HealthCheckWorker>(safeMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }
}
