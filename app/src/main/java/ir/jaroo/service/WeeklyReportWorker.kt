package ir.jaroo.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.jaroo.MainActivity
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.util.WeeklyReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * A weekly, read-only summary: what was freed, what the trash holds, and how
 * old the last scan is. It never deletes anything.
 */
object WeeklyReportScheduler {

    const val WORK_NAME = "jaroo_weekly_report"
    const val CHANNEL_ID = "jaroo_weekly"
    const val NOTIFICATION_ID = 1004

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WeeklyReportWorker>(7, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "گزارش هفتگی",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "خلاصهٔ هفتگی حافظه" }
        )
    }

    fun notification(context: Context, text: String) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("گزارش هفتگی جارو")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    5,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .setAutoCancel(true)
            .build()
}

class WeeklyReportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = DatabaseModule.provideDatabase(applicationContext)
        val trashRepo = TrashRepository(db)
        val scanRepo = ScanRepository(db)

        val freed = withContext(Dispatchers.IO) {
            runCatching { trashRepo.sumPurgedSize() }.getOrDefault(0L)
        }
        val trash = withContext(Dispatchers.IO) {
            runCatching { trashRepo.sumActiveSize() }.getOrDefault(0L)
        }
        val lastScan = withContext(Dispatchers.IO) {
            runCatching { scanRepo.getLatestSession()?.completedAt }.getOrNull()
        }
        val scanAgeDays = if (lastScan == null || lastScan <= 0L) {
            Int.MAX_VALUE
        } else {
            ((System.currentTimeMillis() - lastScan) / (24L * 60 * 60 * 1000)).toInt()
        }

        if (!WeeklyReport.worthNotifying(freed, trash, 0L)) return Result.success()

        val text = WeeklyReport.summary(
            freedBytes = freed,
            trashBytes = trash,
            reclaimableBytes = 0L,
            scanAgeDays = scanAgeDays
        )
        WeeklyReportScheduler.ensureChannel(applicationContext)
        applicationContext.getSystemService(android.app.NotificationManager::class.java)
            ?.notify(
                WeeklyReportScheduler.NOTIFICATION_ID,
                WeeklyReportScheduler.notification(applicationContext, text)
            )
        return Result.success()
    }
}
