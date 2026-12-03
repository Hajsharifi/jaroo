package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile

/** How one folder changed between two scans. */
data class FolderGrowth(
    val path: String,
    val name: String,
    val previousBytes: Long,
    val currentBytes: Long,
    val addedCount: Int,
    val removedCount: Int
) {
    val deltaBytes: Long
        get() = currentBytes - previousBytes
}

/** Pure diff of folder sizes between the previous and current scan. */
object FolderGrowthCalculator {

    fun compare(previous: List<ScannedFile>, current: List<ScannedFile>): List<FolderGrowth> {
        fun folderOf(path: String): String = path.substringBeforeLast('/', "")

        val previousByFolder = previous.groupBy { folderOf(it.path) }
            .mapValues { entry -> entry.value.sumOf { it.sizeBytes } }
        val currentByFolder = current.groupBy { folderOf(it.path) }
            .mapValues { entry -> entry.value.sumOf { it.sizeBytes } }
        val previousPaths = previous.mapTo(mutableSetOf()) { it.path }
        val currentPaths = current.mapTo(mutableSetOf()) { it.path }

        return (previousByFolder.keys + currentByFolder.keys).map { folder ->
            val added = current.count { folderOf(it.path) == folder && it.path !in previousPaths }
            val removed = previous.count { folderOf(it.path) == folder && it.path !in currentPaths }
            FolderGrowth(
                path = folder,
                name = folder.substringAfterLast('/').ifBlank { folder },
                previousBytes = previousByFolder[folder] ?: 0L,
                currentBytes = currentByFolder[folder] ?: 0L,
                addedCount = added,
                removedCount = removed
            )
        }.sortedByDescending { it.deltaBytes }
    }
}
