package ir.jaroo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ir.jaroo.MainActivity
import ir.jaroo.R
import ir.jaroo.scan.metadata.AndroidStorageStatsProvider

/** Compact 2x1 widget: free space at a glance, tap to open the app. */
class CompactWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CompactWidgetProvider::class.java)
            )
            ids.forEach { id -> manager.updateAppWidget(id, buildViews(context)) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_compact)
            val storage = runCatching { AndroidStorageStatsProvider().read() }.getOrNull()

            views.setTextViewText(
                R.id.compact_free,
                storage?.let { WidgetText.freeSpace(it.freeBytes) } ?: "فضای آزاد نامشخص"
            )
            views.setTextViewText(
                R.id.compact_total,
                storage?.let { WidgetText.total(it.totalBytes) } ?: ""
            )
            views.setOnClickPendingIntent(R.id.compact_open, openPendingIntent(context))
            views.setOnClickPendingIntent(R.id.compact_root, openPendingIntent(context))
            return views
        }

        private fun openPendingIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                12,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
