package ir.jaroo.util

/**
 * Decides when the trash is worth a reminder.
 *
 * Nothing is ever deleted automatically: the reminder only tells the user that
 * the trash holds space they could reclaim.
 */
object TrashReminder {

    const val MIN_BYTES = 500L * 1024 * 1024
    const val MIN_INTERVAL_DAYS = 7

    fun shouldNotify(
        trashBytes: Long,
        lastNotifiedAtMs: Long,
        nowMs: Long,
        minBytes: Long = MIN_BYTES,
        minIntervalDays: Int = MIN_INTERVAL_DAYS
    ): Boolean {
        if (trashBytes < minBytes) return false
        if (lastNotifiedAtMs <= 0L) return true
        val interval = minIntervalDays.toLong() * 24L * 60 * 60 * 1000
        return nowMs - lastNotifiedAtMs >= interval
    }
}
