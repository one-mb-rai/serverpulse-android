package dev.serverpulse.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.graphics.toColorInt
import android.widget.RemoteViews
import dev.serverpulse.app.MainActivity
import dev.serverpulse.app.R
import dev.serverpulse.app.data.AlertSettingsStore
import java.util.Locale

class ServerPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = AlertSettingsStore(context).loadWidgetSnapshot()
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_serverpulse)
            views.setTextViewText(R.id.widget_server_name, snapshot.serverName)
            views.setTextViewText(R.id.widget_cpu, snapshot.cpuText)
            views.setTextViewText(R.id.widget_ram, snapshot.ramText)

            val dotColor = if (snapshot.online) COLOR_GREEN else COLOR_RED
            views.setTextColor(R.id.widget_status_dot, dotColor)

            val (hddLabel, hddColor) = when (snapshot.hddState.lowercase(Locale.US)) {
                "standby", "sleep" -> "HDD SLEEP" to COLOR_GREEN
                "active", "active/idle" -> "HDD ACTIVE" to COLOR_AMBER
                "offline" -> "OFFLINE" to COLOR_RED
                "n/a" -> "NO HDD" to COLOR_SLATE
                else -> snapshot.hddState.uppercase(Locale.US) to COLOR_SLATE
            }
            views.setTextViewText(R.id.widget_hdd_pill, hddLabel)
            views.setTextColor(R.id.widget_hdd_pill, hddColor)

            val launchIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private val COLOR_GREEN = "#3FB950".toColorInt()
        private val COLOR_AMBER = "#D29922".toColorInt()
        private val COLOR_RED = "#F85149".toColorInt()
        private val COLOR_SLATE = "#8B949E".toColorInt()

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, ServerPulseWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val intent = Intent(context, ServerPulseWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
