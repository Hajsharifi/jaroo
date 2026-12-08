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
    const val REMINDER_CHANNEL_ID = "jaroo_reminder"
    const val RESULT_CHANNEL_ID = "jaroo_scan_result"
    const val NOTIFICATION_ID = 1001
    const val REMINDER_ID = 1002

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

    fun ensureReminderChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            "یادآور اسکن",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "یادآوری دوره‌ای برای اسکن حافظه"
        }
        manager.createNotificationChannel(channel)
    }

    fun ensureResultChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            RESULT_CHANNEL_ID,
            "نتیجهٔ اسکن",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "وقتی اسکن تمام می‌شود"
        }
        manager.createNotificationChannel(channel)
    }

    fun reminderNotification(context: Context) =
        NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("وقت اسکن حافظه است")
            .setContentText("جارو می‌تواند دوباره تکراری‌ها و فایل‌های بزرگ را پیدا کند.")
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    context,
                    3,
                    android.content.Intent(context, ir.jaroo.MainActivity::class.java),
                    android.app.PendingIntent.FLAG_IMMUTABLE or
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .setAutoCancel(true)
            .build()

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
        NotificationCompat.Builder(context, RESULT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("اسکن جارو ناموفق بود")
            .setContentText(message)
            .setAutoCancel(true)
            .build()

    fun finishedNotification(
        context: Context,
        filesSeen: Int,
        bytesScanned: Long,
        duplicateGroups: Int = 0,
        openDuplicates: android.app.PendingIntent? = null
    ) = NotificationCompat.Builder(context, RESULT_CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_search)
        .setContentTitle("اسکن جارو پایان یافت")
        .setContentIntent(
            android.app.PendingIntent.getActivity(
                context,
                6,
                android.content.Intent(context, ir.jaroo.MainActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
                android.app.PendingIntent.FLAG_IMMUTABLE or
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .setContentText(
            if (duplicateGroups > 0) {
                "${filesSeen.toString().toPersianDigits()} فایل بررسی شد · " +
                    "${duplicateGroups.toString().toPersianDigits()} گروه تکراری پیدا شد"
            } else {
                "${filesSeen.toString().toPersianDigits()} فایل بررسی شد"
            }
        )
        .setAutoCancel(true)
        .apply {
            if (duplicateGroups > 0 && openDuplicates != null) {
                addAction(0, "دیدن تکراری‌ها", openDuplicates)
            }
        }
        .build()
}
