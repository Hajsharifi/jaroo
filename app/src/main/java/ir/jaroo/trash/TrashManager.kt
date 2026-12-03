package ir.jaroo.trash

import android.content.Context
import android.os.Environment
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.TrashEntry
import ir.jaroo.data.db.entity.TrashState
import ir.jaroo.data.repo.TrashRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class MoveResult(
    val moved: Int,
    val failed: Int,
    val movedBytes: Long,
    /** Trash rows created by this move, so the UI can offer an immediate undo. */
    val entryIds: List<Long> = emptyList()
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
 *
 * Every filesystem mutation is preceded by a journal write ([TrashState]), so a
 * process death mid-operation is finished or undone by [recover] on the next
 * start instead of leaving a file that no row points at.
 */
class TrashManager(
    private val trashRoot: File,
    private val repository: TrashRepository,
    private val notifier: MediaStoreNotifier,
    private val ops: FileOps = RealFileOps,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun moveToTrash(files: List<ScannedFile>): MoveResult = withContext(Dispatchers.IO) {
        processLock.withLock {
            if (!ops.exists(trashRoot)) trashRoot.mkdirs()
            ensureNoMedia()

            var moved = 0
            var failed = 0
            var movedBytes = 0L
            val entryIds = mutableListOf<Long>()
            val seenPaths = mutableSetOf<String>()

            for (file in files) {
                if (!seenPaths.add(file.path)) continue
                val source = File(file.path)
                if (!ops.isFile(source)) {
                    failed++
                    continue
                }
                // The scan row can be stale: the user may have edited, replaced
                // or deleted the file since the scan. Never trash a file whose
                // size or modification time no longer matches what was reviewed.
                if (!isFresh(source, file)) {
                    failed++
                    continue
                }

                val target = uniqueTarget(source.name)

                // The row exists before the file moves. If this write fails there
                // is no recovery breadcrumb, so the file is left untouched.
                val entryId = try {
                    repository.insertEntry(
                        TrashEntry(
                            originalPath = source.absolutePath,
                            trashPath = target.absolutePath,
                            name = source.name,
                            sizeBytes = file.sizeBytes,
                            mimeType = file.mimeType,
                            trashedAt = clock(),
                            originalLastModified = file.lastModifiedEpochMs,
                            scanSessionId = file.scanSessionId,
                            state = TrashState.MOVING
                        )
                    )
                } catch (t: Throwable) {
                    failed++
                    continue
                }

                if (!moveFile(source, target)) {
                    runCatching { repository.deleteEntry(entryId) }
                    failed++
                    continue
                }

                // The file is in the trash. If this update fails, recovery still
                // finds the row in MOVING and completes it.
                runCatching { repository.markTrashed(entryId) }
                // The scan row must stop offering it as a recommendation.
                runCatching {
                    repository.markScannedFileDeleted(source.absolutePath, file.scanSessionId, clock())
                }
                notifier.onFileMoved(source.absolutePath, target.absolutePath)
                moved++
                movedBytes += file.sizeBytes
                entryIds += entryId
            }

            MoveResult(
                moved = moved,
                failed = failed,
                movedBytes = movedBytes,
                entryIds = entryIds
            )
        }
    }

    suspend fun restore(ids: List<Long>): RestoreResult = withContext(Dispatchers.IO) {
        processLock.withLock {
            var restored = 0
            var failed = 0

            for (id in ids) {
                val entry = repository.getEntryById(id)
                if (entry == null || entry.isPurged || entry.isRestored) {
                    failed++
                    continue
                }
                if (entry.state != TrashState.TRASHED && entry.state != TrashState.RESTORING) {
                    failed++
                    continue
                }
                if (entry.originalPath.isBlank()) {
                    // Adopted from an interrupted move: we know it is ours but
                    // not where it came from, so it can be purged, not restored.
                    failed++
                    continue
                }

                val source = File(entry.trashPath)
                if (!ops.isFile(source)) {
                    failed++
                    continue
                }

                val original = File(entry.originalPath)
                val destination = if (ops.exists(original)) uniqueSibling(original) else original
                destination.parentFile?.mkdirs()

                // Record where the file is going before it goes there.
                val journalled = try {
                    repository.markRestoring(id, destination.absolutePath)
                    true
                } catch (t: Throwable) {
                    false
                }
                if (!journalled) {
                    failed++
                    continue
                }

                if (!moveFile(source, destination)) {
                    runCatching { repository.markTrashed(id) }
                    failed++
                    continue
                }

                repository.markRestored(id, clock())
                runCatching { repository.markScannedFilePresent(entry.originalPath, clock()) }
                notifier.onFileMoved(source.absolutePath, destination.absolutePath)
                restored++
            }

            RestoreResult(restored = restored, failed = failed)
        }
    }

    suspend fun empty(): EmptyResult = withContext(Dispatchers.IO) {
        processLock.withLock {
            val entries = repository.getActiveEntriesSync()
            var purged = 0
            var freed = 0L

            for (entry in entries) {
                val file = File(entry.trashPath)
                runCatching { repository.markPurging(entry.id) }

                val deleted = !ops.exists(file) || ops.delete(file)
                if (!deleted) {
                    runCatching { repository.markTrashed(entry.id) }
                    continue
                }

                repository.markPurged(entry.id, clock())
                notifier.onFileDeleted(entry.trashPath)
                purged++
                freed += entry.sizeBytes
            }

            EmptyResult(purged = purged, freedBytes = freed)
        }
    }

    /**
     * Finishes or undoes operations a crash interrupted. Safe to call on every
     * start: it only looks at in-flight rows and resolves each to a terminal
     * state using what is actually on disk.
     *
     * @return how many entries were repaired.
     */
    suspend fun recover(): Int = withContext(Dispatchers.IO) {
        processLock.withLock {
            if (!ops.exists(trashRoot)) return@withLock 0
            ensureNoMedia()

            var repaired = 0
            for (entry in repository.getPendingEntriesSync()) {
                when (entry.state) {
                    TrashState.MOVING -> recoverMove(entry)
                    TrashState.RESTORING -> recoverRestore(entry)
                    TrashState.PURGING -> recoverPurge(entry)
                    else -> continue
                }
                repaired++
            }
            repaired + adoptOrphans()
        }
    }

    /**
     * Beta 8 could move a file and then fail to write its row. Those files sit
     * in our own trash folder with nothing pointing at them, so they are
     * invisible: not in the category, not in the trash. Adopt them.
     *
     * Their original path is unknown, so they can be purged but not restored.
     */
    private suspend fun adoptOrphans(): Int {
        val known = repository.allTrashPaths().toSet()
        val orphans = trashRoot.listFiles()
            ?.filter { it.isFile && it.name != ".nomedia" && it.absolutePath !in known }
            ?: return 0

        var adopted = 0
        for (file in orphans) {
            val inserted = runCatching {
                repository.insertEntry(
                    TrashEntry(
                        originalPath = "",
                        trashPath = file.absolutePath,
                        name = file.name,
                        sizeBytes = file.length(),
                        mimeType = null,
                        trashedAt = file.lastModified(),
                        originalLastModified = file.lastModified(),
                        scanSessionId = null,
                        state = TrashState.TRASHED
                    )
                )
            }.isSuccess
            if (inserted) adopted++
        }
        return adopted
    }

    /** Keeps the trash out of the gallery; the notifier only removes the old path. */
    private fun ensureNoMedia() {
        val marker = File(trashRoot, ".nomedia")
        if (!marker.exists()) runCatching { marker.writeText("") }
    }

    private fun isFresh(source: File, row: ScannedFile): Boolean {
        if (source.length() != row.sizeBytes) return false
        if (row.lastModifiedEpochMs > 0L) {
            val delta = abs(source.lastModified() - row.lastModifiedEpochMs)
            if (delta > 2_000L) return false
        }
        return true
    }

    private suspend fun recoverMove(entry: TrashEntry) {
        val trash = File(entry.trashPath)
        val original = File(entry.originalPath)
        when {
            // A copy fallback copied the file but never removed the source.
            // The original is authoritative, so drop our copy and the row.
            ops.isFile(trash) && ops.isFile(original) ->
                if (ops.delete(trash)) repository.deleteEntry(entry.id)
                else repository.markTrashed(entry.id)

            ops.isFile(trash) -> {
                repository.markTrashed(entry.id)
                notifier.onFileMoved(entry.originalPath, entry.trashPath)
            }

            // The move never happened, or the source disappeared on its own.
            else -> repository.deleteEntry(entry.id)
        }
    }

    private suspend fun recoverRestore(entry: TrashEntry) {
        val trash = File(entry.trashPath)
        val destination = entry.pendingPath?.let(::File)
        when {
            // The copy reached its destination; the source delete was lost.
            destination != null && ops.isFile(destination) && ops.isFile(trash) ->
                if (ops.delete(trash)) {
                    repository.markRestored(entry.id, clock())
                    notifier.onFileMoved(entry.trashPath, destination.path)
                } else {
                    repository.markTrashed(entry.id)
                }

            destination != null && ops.isFile(destination) -> {
                repository.markRestored(entry.id, clock())
                notifier.onFileMoved(entry.trashPath, destination.path)
            }

            // The restore never started.
            ops.isFile(trash) -> repository.markTrashed(entry.id)

            // Nothing is left to manage; the file vanished on its own.
            else -> repository.deleteEntry(entry.id)
        }
    }

    private suspend fun recoverPurge(entry: TrashEntry) {
        if (ops.exists(File(entry.trashPath))) {
            repository.markTrashed(entry.id)
        } else {
            repository.markPurged(entry.id, clock())
            notifier.onFileDeleted(entry.trashPath)
        }
    }

    /**
     * Rename when possible, otherwise copy, verify the copy, then delete the
     * source. A failed attempt never leaves a half-written target behind.
     */
    private fun moveFile(source: File, target: File): Boolean = try {
        if (ops.rename(source, target)) {
            true
        } else {
            val expected = ops.length(source)
            when {
                !ops.copy(source, target) -> {
                    ops.delete(target)
                    false
                }

                ops.length(target) != expected -> {
                    ops.delete(target)
                    false
                }

                !ops.delete(source) -> {
                    ops.delete(target)
                    false
                }

                else -> true
            }
        }
    } catch (t: Throwable) {
        runCatching { ops.delete(target) }
        false
    }

    internal fun uniqueTarget(name: String): File = uniqueIn(trashRoot, name)

    private fun uniqueSibling(file: File): File {
        val parent = file.parentFile ?: return file
        return uniqueIn(parent, file.name)
    }

    private fun uniqueIn(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!ops.exists(candidate)) return candidate

        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            candidate = File(dir, "$base ($index)$ext")
            if (!ops.exists(candidate)) return candidate
            index++
        }
    }

    companion object {
        /**
         * User operations and startup recovery must not interleave: recovery
         * that ran while a fresh move was between its journal write and the
         * rename would delete a perfectly good row.
         */
        private val processLock = Mutex()

        fun rootFor(context: Context): File = File(
            Environment.getExternalStorageDirectory(),
            "Android/media/${context.packageName}/trash"
        )

        fun create(context: Context): TrashManager = TrashManager(
            trashRoot = rootFor(context),
            repository = TrashRepository(JarooDatabase.getInstance(context)),
            notifier = AndroidMediaStoreNotifier(context)
        )
    }
}
