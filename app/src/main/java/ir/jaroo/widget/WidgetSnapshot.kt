package ir.jaroo.widget

import android.content.Context

/** Last completed scan, cached in SharedPreferences for the widget. */
data class LastScanSnapshot(
    val filesSeen: Int,
    val bytesScanned: Long,
    val completedAt: Long
)

/**
 * The widget is built synchronously by RemoteViews, so it cannot await Room.
 * ScanService writes this tiny snapshot when a scan finishes.
 */
object WidgetSnapshot {

    private const val PREFS = "jaroo_widget"
    private const val KEY_FILES = "last_files"
    private const val KEY_BYTES = "last_bytes"
    private const val KEY_AT = "last_at"

    fun save(context: Context, filesSeen: Int, bytesScanned: Long, completedAt: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_FILES, filesSeen)
            .putLong(KEY_BYTES, bytesScanned)
            .putLong(KEY_AT, completedAt)
            .apply()
    }

    fun lastScan(context: Context): LastScanSnapshot? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_AT, 0L)
        if (at <= 0L) return null
        return LastScanSnapshot(
            filesSeen = prefs.getInt(KEY_FILES, 0),
            bytesScanned = prefs.getLong(KEY_BYTES, 0L),
            completedAt = at
        )
    }
}
