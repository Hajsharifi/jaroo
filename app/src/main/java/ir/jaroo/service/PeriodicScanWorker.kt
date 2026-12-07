package ir.jaroo.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.di.DatabaseModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Starts a scan automatically on a regular cadence.
 *
 * Opt-in and off by default. Android 12+ forbids starting a foreground service
 * from the background, so when the system refuses, the worker posts the reminder
 * instead of crashing — the user still gets told a scan is due.
 */
class PeriodicScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        val enabled = runCatching { settings.periodicScanEnabled.first() }.getOrDefault(false)
        if (!enabled) return Result.success()

        val days = runCatching { settings.scanReminderDays.first() }.getOrDefault(7)
        val lastScan = withContext(Dispatchers.IO) {
            runCatching {
                ScanRepository(DatabaseModule.provideDatabase(applicationContext))
                    .getLatestSession()?.completedAt
            }.getOrNull()
        }
        if (!ScanReminder.isDue(lastScan, System.currentTimeMillis(), days)) {
            return Result.success()
        }

        val started = runCatching {
            ScanService.start(applicationContext)
        }.isSuccess

        if (!started) {
            ScanNotifications.ensureReminderChannel(applicationContext)
            applicationContext.getSystemService(android.app.NotificationManager::class.java)
                ?.notify(
                    ScanNotifications.REMINDER_ID,
                    ScanNotifications.reminderNotification(applicationContext)
                )
        }
        return Result.success()
    }
}

object PeriodicScanScheduler {
    const val WORK_NAME = "jaroo_periodic_scan"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<PeriodicScanWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
