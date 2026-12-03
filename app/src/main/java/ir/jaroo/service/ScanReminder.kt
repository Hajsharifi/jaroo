package ir.jaroo.service

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Opt-in periodic reminder to run a scan. It never starts a scan by itself:
 * the notification only opens the app.
 */
object ScanReminder {

    const val WORK_NAME = "jaroo_scan_reminder"
    const val DEFAULT_DAYS = 7
    val ALLOWED_DAYS = listOf(3, 7, 14, 30)

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** True when no scan has run yet, or the last one is older than the interval. */
    fun isDue(lastScanEpochMs: Long?, nowEpochMs: Long, intervalDays: Int): Boolean {
        if (lastScanEpochMs == null || lastScanEpochMs <= 0L) return true
        val interval = intervalDays.coerceAtLeast(1) * DAY_MS
        return nowEpochMs - lastScanEpochMs >= interval
    }

    fun schedule(context: Context, enabled: Boolean, intervalDays: Int) {
        val manager = WorkManager.getInstance(context)
        if (!enabled) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<ScanReminderWorker>(
            intervalDays.coerceAtLeast(1).toLong(),
            TimeUnit.DAYS
        ).build()
        manager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
