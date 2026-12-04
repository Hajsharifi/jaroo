package ir.jaroo.util

/** One app's share of storage, as reported by StorageStatsManager. */
data class AppStorageEntry(
    val packageName: String,
    val label: String,
    val dataBytes: Long,
    val cacheBytes: Long = 0,
    val appBytes: Long = 0
) {
    val totalBytes: Long
        get() = appBytes + dataBytes + cacheBytes
}

/** Pure ranking/formatting for the app-storage screen. */
object AppStorageRanking {

    fun rank(entries: List<AppStorageEntry>, limit: Int = Int.MAX_VALUE): List<AppStorageEntry> =
        entries
            .filter { it.totalBytes > 0 }
            .sortedWith(compareByDescending<AppStorageEntry> { it.totalBytes }.thenBy { it.label })
            .take(limit.coerceAtLeast(1))

    fun total(entries: List<AppStorageEntry>): Long = entries.sumOf { it.totalBytes }
}
