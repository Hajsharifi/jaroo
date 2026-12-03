package ir.jaroo.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.di.DatabaseModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Posts the opt-in "time to scan" reminder. It checks the last completed scan
 * first, so a user who scanned yesterday is not nagged by a stale schedule.
 */
class ScanReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        val enabled = runCatching { settings.scanReminderEnabled.first() }.getOrDefault(false)
        if (!enabled) return Result.success()

        val days = runCatching { settings.scanReminderDays.first() }
            .getOrDefault(ScanReminder.DEFAULT_DAYS)
        val lastScan = withContext(Dispatchers.IO) {
            runCatching {
                ScanRepository(DatabaseModule.provideDatabase(applicationContext))
                    .getLatestSession()?.completedAt
            }.getOrNull()
        }
        if (!ScanReminder.isDue(lastScan, System.currentTimeMillis(), days)) {
            return Result.success()
        }

        ScanNotifications.ensureReminderChannel(applicationContext)
        val manager = applicationContext.getSystemService(android.app.NotificationManager::class.java)
        manager?.notify(
            ScanNotifications.REMINDER_ID,
            ScanNotifications.reminderNotification(applicationContext)
        )
        return Result.success()
    }
}
