package ir.jaroo.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ir.jaroo.MainActivity
import ir.jaroo.util.formatBytesPrecise
import java.util.concurrent.TimeUnit

/**
 * A daily check that tells the user when the trash holds enough space to be
 * worth reviewing. It never deletes anything: the notification only opens the
 * trash screen.
 */
object TrashReminderScheduler {

    const val WORK_NAME = "jaroo_trash_reminder"
    const val CHANNEL_ID = "jaroo_trash"
    const val NOTIFICATION_ID = 1003

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<TrashReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "یادآور سبد",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "یادآوری وقتی سبد جارو فضای قابل توجهی گرفته است"
        }
        manager.createNotificationChannel(channel)
    }

    fun notification(context: Context, trashBytes: Long) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_delete)
            .setContentTitle("سبد جارو ${trashBytes.formatBytesPrecise()} فضا گرفته")
            .setContentText("اگر دیگر لازمشان نداری، سبد را خالی کن تا فضا آزاد شود.")
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    4,
                    Intent(context, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_ROUTE, "trash"),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .setAutoCancel(true)
            .build()
}
