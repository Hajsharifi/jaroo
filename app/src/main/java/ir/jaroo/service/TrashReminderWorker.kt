package ir.jaroo.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.util.TrashReminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Posts the "your trash holds space" reminder. It only reads the trash size;
 * nothing is deleted and nothing is moved.
 */
class TrashReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        val enabled = runCatching { settings.trashReminderEnabled.first() }.getOrDefault(true)
        if (!enabled) return Result.success()

        val lastAt = runCatching { settings.trashReminderLastAt.first() }.getOrDefault(0L)
        val trashBytes = withContext(Dispatchers.IO) {
            runCatching {
                TrashRepository(DatabaseModule.provideDatabase(applicationContext))
                    .getActiveEntriesSync()
                    .sumOf { it.sizeBytes }
            }.getOrDefault(0L)
        }
        val now = System.currentTimeMillis()
        if (!TrashReminder.shouldNotify(trashBytes, lastAt, now)) return Result.success()

        TrashReminderScheduler.ensureChannel(applicationContext)
        applicationContext.getSystemService(android.app.NotificationManager::class.java)
            ?.notify(
                TrashReminderScheduler.NOTIFICATION_ID,
                TrashReminderScheduler.notification(applicationContext, trashBytes)
            )
        runCatching { settings.setTrashReminderLastAt(now) }
        return Result.success()
    }
}
