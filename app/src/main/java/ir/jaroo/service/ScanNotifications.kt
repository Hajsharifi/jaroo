package ir.jaroo.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import ir.jaroo.R

/** Notification channel and builders for the scan foreground service. */
object ScanNotifications {

    const val CHANNEL_ID = "jaroo_scan"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "اسکن حافظه",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "پیشرفت اسکن حافظه توسط جارو"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun progressNotification(
        context: Context,
        filesSeen: Int,
        currentPath: String?,
        cancelAction: android.app.PendingIntent?
    ) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_search)
        .setContentTitle("جارو در حال اسکن است")
        .setContentText(
            if (currentPath != null) {
                "$filesSeen فایل بررسی شد — ${currentPath.substringAfterLast('/')}"
            } else {
                "$filesSeen فایل بررسی شد"
            }
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(0, 0, true)
        .apply { cancelAction?.let { addAction(0, "لغو", it) } }
        .build()

    fun finishedNotification(context: Context, filesSeen: Int, bytesScanned: Long) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("اسکن جارو پایان یافت")
            .setContentText("$filesSeen فایل بررسی شد")
            .setAutoCancel(true)
            .build()
}