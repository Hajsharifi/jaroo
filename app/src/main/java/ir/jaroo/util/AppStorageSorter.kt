package ir.jaroo.util

/** How the app-storage list is ordered. */
enum class AppStorageSort { TOTAL, CACHE, DATA }

/** Pure ordering for the app-storage list. */
object AppStorageSorter {

    fun sort(entries: List<AppStorageEntry>, mode: AppStorageSort): List<AppStorageEntry> =
        when (mode) {
            AppStorageSort.TOTAL -> entries.sortedWith(
                compareByDescending<AppStorageEntry> { it.totalBytes }.thenBy { it.label }
            )
            AppStorageSort.CACHE -> entries.sortedWith(
                compareByDescending<AppStorageEntry> { it.cacheBytes }.thenBy { it.label }
            )
            AppStorageSort.DATA -> entries.sortedWith(
                compareByDescending<AppStorageEntry> { it.dataBytes }.thenBy { it.label }
            )
        }
}
