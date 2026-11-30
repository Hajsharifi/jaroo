package ir.jaroo.trash

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.TrashEntry
import ir.jaroo.data.repo.TrashRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class MoveResult(
    val moved: Int,
    val failed: Int,
    val movedBytes: Long
)

data class RestoreResult(
    val restored: Int,
    val failed: Int
)

data class EmptyResult(
    val purged: Int,
    val freedBytes: Long
)

/**
 * Moves files into the app trash, restores them, and empties the trash.
 *
 * The trash lives on the same volume as the files (Android/media/<pkg>/trash),
 * so moving is an atomic rename whenever possible; a copy+delete fallback covers
 * cross-volume cases. Nothing is ever overwritten: colliding names get a
 * numeric suffix.
 */
class TrashManager(
    private val trashRoot: File,
    private val repository: TrashRepository,
    private val notifier: MediaStoreNotifier,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun moveToTrash(files: List<ScannedFile>): MoveResult = withContext(Dispatchers.IO) {
        if (!trashRoot.exists()) trashRoot.mkdirs()

        var moved = 0
        var failed = 0
        var movedBytes = 0L
        val seenPaths = mutableSetOf<String>()

        for (file in files) {
            if (!seenPaths.add(file.path)) continue
            val source = File(file.path)
            if (!source.isFile) {
                failed++
                continue
            }

            val target = uniqueTarget(source.name)
            val ok = try {
                if (source.renameTo(target)) {
                    true
                } else {
                    source.copyTo(target, overwrite = false)
                    if (!source.delete()) {
                        target.delete()
                        false
                    } else {
                        true
                    }
                }
            } catch (t: Throwable) {
                runCatching { target.delete() }
                false
            }

            if (!ok) {
                failed++
                continue
            }

            repository.insertEntry(
                TrashEntry(
                    originalPath = source.absolutePath,
                    trashPath = target.absolutePath,
                    name = source.name,
                    sizeBytes = file.sizeBytes,
                    mimeType = file.mimeType,
                    trashedAt = clock(),
                    originalLastModified = file.lastModifiedEpochMs,
                    scanSessionId = file.scanSessionId
                )
            )
            notifier.onFileMoved(source.absolutePath, target.absolutePath)
            moved++
            movedBytes += file.sizeBytes
        }

        MoveResult(moved = moved, failed = failed, movedBytes = movedBytes)
    }

    suspend fun restore(ids: List<Long>): RestoreResult = withContext(Dispatchers.IO) {
        var restored = 0
        var failed = 0

        for (id in ids) {
            val entry = repository.getEntryById(id)
            if (entry == null || entry.isPurged || entry.isRestored) {
                failed++
                continue
            }

            val source = File(entry.trashPath)
            if (!source.isFile) { failed++; continue }

            val original = File(entry.originalPath)
            val destination = if (original.exists()) uniqueSibling(original) else original
            destination.parentFile?.mkdirs()

            val ok = try {
                if (source.renameTo(destination)) true
                else {
                    source.copyTo(destination, overwrite = false)
                    if (!source.delete()) {
                        destination.delete()
                        false
                    } else true
                }
            } catch (t: Throwable) {
                runCatching { destination.delete() }
                false
            }

            if (!ok) { failed++; continue }

            repository.markRestored(id, clock())
            notifier.onFileMoved(source.absolutePath, destination.absolutePath)
            restored++
        }

        RestoreResult(restored = restored, failed = failed)
    }

    suspend fun empty(): EmptyResult = withContext(Dispatchers.IO) {
        val entries = repository.getActiveEntriesSync()
        var purged = 0
        var freed = 0L

        for (entry in entries) {
            val file = File(entry.trashPath)
            val deleted = !file.exists() || file.delete()
            if (!deleted) continue
            repository.markPurged(entry.id, clock())
            notifier.onFileDeleted(entry.trashPath)
            purged++
            freed += entry.sizeBytes
        }

        EmptyResult(purged = purged, freedBytes = freed)
    }

    internal fun uniqueTarget(name: String): File = uniqueIn(trashRoot, name)

    private fun uniqueSibling(file: File): File {
        val parent = file.parentFile ?: return file
        return uniqueIn(parent, file.name)
    }

    private fun uniqueIn(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate

        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            candidate = File(dir, "$base ($index)$ext")
            if (!candidate.exists()) return candidate
            index++
        }
    }
}