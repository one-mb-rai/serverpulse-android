package dev.serverpulse.app.data

import android.content.Context
import androidx.core.content.edit

data class AlertSettings(
    val intervalMinutes: Int = 0, // 0 = Off, 15, 30, 60
    val cpuTempThresholdC: Int = 80,
    val hddTempThresholdC: Int = 55,
    val pinnedServerId: String? = null
)

class AlertSettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AlertSettings = AlertSettings(
        intervalMinutes = prefs.getInt(KEY_INTERVAL, 0),
        cpuTempThresholdC = prefs.getInt(KEY_CPU_TEMP, 80),
        hddTempThresholdC = prefs.getInt(KEY_HDD_TEMP, 55),
        pinnedServerId = prefs.getString(KEY_PINNED_SERVER, null)
    )

    fun save(settings: AlertSettings) {
        prefs.edit {
            putInt(KEY_INTERVAL, settings.intervalMinutes)
            putInt(KEY_CPU_TEMP, settings.cpuTempThresholdC.coerceIn(40, 110))
            putInt(KEY_HDD_TEMP, settings.hddTempThresholdC.coerceIn(30, 85))
            putString(KEY_PINNED_SERVER, settings.pinnedServerId)
        }
    }

    fun getConsecutiveFailures(serverId: String): Int =
        prefs.getInt(KEY_FAIL_PREFIX + serverId, 0)

    fun setConsecutiveFailures(serverId: String, count: Int) {
        prefs.edit { putInt(KEY_FAIL_PREFIX + serverId, count) }
    }

    fun getLastAlertTime(key: String): Long =
        prefs.getLong(KEY_LAST_ALERT_PREFIX + key, 0L)

    fun setLastAlertTime(key: String, epochMs: Long) {
        prefs.edit { putLong(KEY_LAST_ALERT_PREFIX + key, epochMs) }
    }

    fun saveWidgetSnapshot(
        serverName: String,
        online: Boolean,
        cpuPercent: Double?,
        ramPercent: Double?,
        standbyState: String
    ) {
        prefs.edit()
            .putString(KEY_WIDGET_NAME, serverName)
            .putBoolean(KEY_WIDGET_ONLINE, online)
            .putString(KEY_WIDGET_CPU, cpuPercent?.let { "%.0f%%".format(it) } ?: "—")
            .putString(KEY_WIDGET_RAM, ramPercent?.let { "%.0f%%".format(it) } ?: "—")
            .putString(KEY_WIDGET_HDD, standbyState)
            .putLong(KEY_WIDGET_UPDATED_MS, System.currentTimeMillis())
            .apply()
    }

    fun loadWidgetSnapshot(): WidgetSnapshot = WidgetSnapshot(
        serverName = prefs.getString(KEY_WIDGET_NAME, "ServerPulse") ?: "ServerPulse",
        online = prefs.getBoolean(KEY_WIDGET_ONLINE, false),
        cpuText = prefs.getString(KEY_WIDGET_CPU, "—") ?: "—",
        ramText = prefs.getString(KEY_WIDGET_RAM, "—") ?: "—",
        hddState = prefs.getString(KEY_WIDGET_HDD, "unknown") ?: "unknown",
        updatedMs = prefs.getLong(KEY_WIDGET_UPDATED_MS, 0L)
    )

    companion object {
        private const val PREFS_NAME = "serverpulse_alerts"
        private const val KEY_INTERVAL = "interval_minutes"
        private const val KEY_CPU_TEMP = "cpu_temp_threshold"
        private const val KEY_HDD_TEMP = "hdd_temp_threshold"
        private const val KEY_PINNED_SERVER = "pinned_server_id"
        private const val KEY_FAIL_PREFIX = "fail_count_"
        private const val KEY_LAST_ALERT_PREFIX = "last_alert_"
        private const val KEY_WIDGET_NAME = "widget_name"
        private const val KEY_WIDGET_ONLINE = "widget_online"
        private const val KEY_WIDGET_CPU = "widget_cpu"
        private const val KEY_WIDGET_RAM = "widget_ram"
        private const val KEY_WIDGET_HDD = "widget_hdd"
        private const val KEY_WIDGET_UPDATED_MS = "widget_updated_ms"
    }
}

data class WidgetSnapshot(
    val serverName: String,
    val online: Boolean,
    val cpuText: String,
    val ramText: String,
    val hddState: String,
    val updatedMs: Long
)
