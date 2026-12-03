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
import ir.jaroo.service.ScanService

/**
 * Home-screen widget: free space, total space, and a scan button.
 *
 * Classic RemoteViews are used on purpose: no new widget dependency and the
 * content is a couple of text views plus two pending intents.
 */
class StorageWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SCAN) {
            ScanService.start(context)
        }
        updateAll(context)
    }

    companion object {
        const val ACTION_SCAN = "ir.jaroo.widget.ACTION_SCAN"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, StorageWidgetProvider::class.java)
            )
            ids.forEach { id -> manager.updateAppWidget(id, buildViews(context)) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_storage)
            val storage = runCatching { AndroidStorageStatsProvider().read() }.getOrNull()

            views.setTextViewText(
                R.id.widget_free,
                storage?.let { WidgetText.freeSpace(it.freeBytes) } ?: "فضای آزاد نامشخص"
            )
            views.setTextViewText(
                R.id.widget_total,
                storage?.let { WidgetText.total(it.totalBytes) } ?: ""
            )
            views.setTextViewText(
                R.id.widget_last_scan,
                WidgetText.lastScan(WidgetSnapshot.lastScan(context))
            )
            views.setOnClickPendingIntent(R.id.widget_scan, scanPendingIntent(context))
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent(context))
            return views
        }

        private fun scanPendingIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                10,
                Intent(context, StorageWidgetProvider::class.java).setAction(ACTION_SCAN),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        private fun openPendingIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                11,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
