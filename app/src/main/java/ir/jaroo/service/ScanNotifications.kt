package ir.jaroo.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import ir.jaroo.R
import ir.jaroo.util.toPersianDigits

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

    /** One line of Persian text with the real percentage; pure so it can be tested. */
    fun progressText(percent: Int, filesSeen: Int, currentPath: String?): String {
        val percentText = percent.toString().toPersianDigits()
        val countText = filesSeen.toString().toPersianDigits()
        val suffix = currentPath?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        return if (suffix != null) {
            "$percentText٪ — $countText فایل — $suffix"
        } else {
            "$percentText٪ — $countText فایل"
        }
    }

    fun progressNotification(
        context: Context,
        percent: Int,
        filesSeen: Int,
        currentPath: String?,
        paused: Boolean,
        cancelAction: android.app.PendingIntent?
    ) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_search)
        .setContentTitle(if (paused) "اسکن متوقف شد" else "جارو در حال اسکن است")
        .setContentText(progressText(percent, filesSeen, currentPath))
        .setOngoing(!paused)
        .setOnlyAlertOnce(true)
        .setProgress(100, percent.coerceIn(0, 100), false)
        .apply { cancelAction?.let { addAction(0, "لغو", it) } }
        .build()

    fun failedNotification(context: Context, message: String) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("اسکن جارو ناموفق بود")
            .setContentText(message)
            .setAutoCancel(true)
            .build()

    fun finishedNotification(context: Context, filesSeen: Int, bytesScanned: Long) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("اسکن جارو پایان یافت")
            .setContentText("${filesSeen.toString().toPersianDigits()} فایل بررسی شد")
            .setAutoCancel(true)
            .build()
}
