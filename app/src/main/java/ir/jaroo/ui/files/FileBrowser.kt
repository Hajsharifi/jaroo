package ir.jaroo.ui.files

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.FileKind
import ir.jaroo.util.normalizePersian

enum class FileSort { SIZE, DATE, NAME }

data class FolderSummary(
    val path: String,
    val name: String,
    val count: Int,
    val bytes: Long
)

data class ScanChanges(
    val added: List<ScannedFile> = emptyList(),
    val removed: List<ScannedFile> = emptyList(),
    val grown: List<ScannedFile> = emptyList()
)

/**
 * Pure file-list operations for the browser and the category filter.
 *
 * Keeping all of this outside the ViewModel means the rules can be tested against
 * plain data: no Room, no Android, no Compose.
 */
object FileBrowser {

    fun visible(
        files: List<ScannedFile>,
        kind: FileKind?,
        query: String,
        folder: String?
    ): List<ScannedFile> {
        val needle = normalizePersian(query)
        return files.filter { file ->
            (kind == null || file.kind == kind.name) &&
                (needle.isEmpty() || normalizePersian(file.name).contains(needle)) &&
                (folder == null || file.path.substringBeforeLast('/', "") == folder)
        }
    }

    fun sorted(files: List<ScannedFile>, sort: FileSort): List<ScannedFile> = when (sort) {
        FileSort.SIZE -> files.sortedWith(
            compareByDescending<ScannedFile> { it.sizeBytes }.thenBy { it.name.lowercase() }
        )
        FileSort.DATE -> files.sortedWith(
            compareByDescending<ScannedFile> { it.lastModifiedEpochMs }.thenBy { it.name.lowercase() }
        )
        FileSort.NAME -> files.sortedBy { it.name.lowercase() }
    }

    fun folders(files: List<ScannedFile>, limit: Int = 50): List<FolderSummary> =
        files.groupBy { it.path.substringBeforeLast('/', "") }
            .map { (path, group) ->
                FolderSummary(
                    path = path,
                    name = if (path.isEmpty()) "/" else path.substringAfterLast('/'),
                    count = group.size,
                    bytes = group.sumOf { it.sizeBytes }
                )
            }
            .sortedByDescending { it.bytes }
            .take(limit)

    fun changes(previous: List<ScannedFile>, latest: List<ScannedFile>): ScanChanges {
        val previousByPath = previous.associateBy { it.path }
        val latestByPath = latest.associateBy { it.path }

        val added = latest.filter { it.path !in previousByPath }
        val removed = previous.filter { it.path !in latestByPath }
        val grown = latest.filter { file ->
            val before = previousByPath[file.path] ?: return@filter false
            file.sizeBytes > before.sizeBytes
        }
        return ScanChanges(added = added, removed = removed, grown = grown)
    }
}
