package ir.jaroo.util

/**
 * Picks the apps that have not been opened for a long time.
 *
 * Only apps Android has a usage record for are considered: a package with no
 * record at all is unknown, not unused, and flagging it would be a guess.
 */
object UnusedApps {

    const val DEFAULT_THRESHOLD_DAYS = 180

    /**
     * @param usage last time each package was used, in epoch ms.
     * @param nowMs the current time, passed in so the rule stays pure.
     */
    fun select(
        entries: List<AppStorageEntry>,
        usage: Map<String, Long>,
        nowMs: Long,
        thresholdDays: Int = DEFAULT_THRESHOLD_DAYS
    ): List<AppStorageEntry> {
        val cutoff = nowMs - thresholdDays.toLong() * DAY_MS
        return entries.filter { entry ->
            val lastUsed = usage[entry.packageName] ?: return@filter false
            lastUsed > 0L && lastUsed < cutoff
        }
    }

    fun totalBytes(entries: List<AppStorageEntry>): Long = entries.sumOf { it.totalBytes }

    private const val DAY_MS = 24L * 60 * 60 * 1000
}
