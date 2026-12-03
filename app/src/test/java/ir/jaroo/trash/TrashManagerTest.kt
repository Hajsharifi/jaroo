package ir.jaroo.trash

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.coEvery
import io.mockk.mockk
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.TrashEntry
import ir.jaroo.data.db.entity.TrashState
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.TrashRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrashManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: JarooDatabase
    private lateinit var repo: TrashRepository
    private lateinit var fileRepo: FileRepository
    private lateinit var manager: TrashManager
    private lateinit var trashRoot: File

    private val notifier = object : MediaStoreNotifier {
        val moved = mutableListOf<Pair<String, String>>()
        val deleted = mutableListOf<String>()
        override fun onFileMoved(oldPath: String, newPath: String) {
            moved += oldPath to newPath
        }
        override fun onFileDeleted(path: String) {
            deleted += path
        }
    }

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = TrashRepository(db)
        fileRepo = FileRepository(db)
        trashRoot = File(tmp.root, "trash")
        manager = TrashManager(trashRoot, repo, notifier) { 1_000L }
    }

    @After
    fun tearDown() = db.close()

    private fun scanned(path: File, size: Long = path.length()) = ScannedFile(
        path = path.absolutePath,
        name = path.name,
        sizeBytes = size,
        lastModifiedEpochMs = path.lastModified(),
        mimeType = "image/jpeg",
        width = 1,
        height = 1,
        durationMs = null,
        scanSessionId = 1
    )

    private fun source(name: String, content: String = "x"): File {
        val f = File(tmp.root, name)
        f.parentFile?.mkdirs()
        f.writeText(content)
        return f
    }

    @Test
    fun moveToTrashRelocatesFileAndRecordsEntry() = runBlocking {
        val f = source("a.jpg")
        val result = manager.moveToTrash(listOf(scanned(f)))

        assertEquals(1, result.moved)
        assertEquals(0, result.failed)
        assertFalse(f.exists())
        assertTrue("trash must stay out of the gallery", File(trashRoot, ".nomedia").exists())

        val entries = repo.getActiveEntriesSync()
        assertEquals(1, entries.size)
        assertTrue(File(entries[0].trashPath).exists())
        assertEquals(1, notifier.moved.size)
    }

    @Test
    fun moveResultCarriesEntryIdsForUndo() = runBlocking {
        val f = source("undo.jpg")
        val result = manager.moveToTrash(listOf(scanned(f)))

        assertEquals(1, result.entryIds.size)
        val restored = manager.restore(result.entryIds)
        assertEquals(1, restored.restored)
        assertTrue(f.exists())
    }

    @Test
    fun restoreRoundTrip() = runBlocking {
        val f = source("b.jpg")
        manager.moveToTrash(listOf(scanned(f)))
        val entry = repo.getActiveEntriesSync().first()

        val result = manager.restore(listOf(entry.id))

        assertEquals(1, result.restored)
        assertTrue(File(entry.originalPath).exists())
        assertTrue(repo.getActiveEntriesSync().isEmpty())
    }

    @Test
    fun collidingNamesGetSuffix() = runBlocking {
        val a = source("same.jpg", "one")
        val b = source("dir/same.jpg", "two")

        manager.moveToTrash(listOf(scanned(a), scanned(b)))

        val names = repo.getActiveEntriesSync().map { File(it.trashPath).name }.sorted()
        assertEquals(listOf("same (1).jpg", "same.jpg"), names)
    }

    @Test
    fun restoreNeverOverwritesExistingFile() = runBlocking {
        val f = source("c.jpg", "original")
        manager.moveToTrash(listOf(scanned(f)))
        val entry = repo.getActiveEntriesSync().first()

        // A new file appears at the original path before restoring.
        File(entry.originalPath).writeText("new")

        manager.restore(listOf(entry.id))

        assertEquals("new", File(entry.originalPath).readText())
        val restoredCopy = File(tmp.root, "c (1).jpg")
        assertTrue(restoredCopy.exists())
    }

    @Test
    fun missingFileCountsAsFailure() = runBlocking {
        val ghost = File(tmp.root, "ghost.jpg")
        val result = manager.moveToTrash(listOf(scanned(ghost)))

        assertEquals(0, result.moved)
        assertEquals(1, result.failed)
    }

    @Test
    fun emptyPurgesFilesAndReportsFreedBytes() = runBlocking {
        val a = source("d.jpg")
        val b = source("e.jpg")
        manager.moveToTrash(listOf(scanned(a), scanned(b)))

        val result = manager.empty()

        assertEquals(2, result.purged)
        assertEquals(2L, result.freedBytes)
        assertTrue(repo.getActiveEntriesSync().isEmpty())
        assertTrue(trashRoot.listFiles().orEmpty().none { it.name != ".nomedia" })
        assertEquals(2, notifier.deleted.size)
    }

    @Test
    fun refusesAFileThatChangedSinceTheScan() = runBlocking {
        val f = source("changed.jpg", "old")
        val row = scanned(f)
        f.writeText("new content")

        val result = manager.moveToTrash(listOf(row))

        assertEquals(0, result.moved)
        assertEquals(1, result.failed)
        assertTrue(f.exists())
    }

    @Test
    fun samePathIsOnlyMovedOnce() = runBlocking {
        val f = source("f.jpg")
        val entry = scanned(f)

        val result = manager.moveToTrash(listOf(entry, entry))

        assertEquals(1, result.moved)
        assertEquals(1, repo.getActiveEntriesSync().size)
    }

    @Test
    fun trashingHidesTheFileFromItsScanCategory() = runBlocking {
        val f = source("shot.jpg")
        val id = scannedRow(f)

        manager.moveToTrash(listOf(scanned(f)))

        assertTrue(
            "a trashed file must not stay in its recommendation category",
            fileRepo.getFileById(id)!!.isDeleted
        )
    }

    @Test
    fun restoringBringsTheFileBackToItsScanCategory() = runBlocking {
        val f = source("shot2.jpg")
        val id = scannedRow(f)
        manager.moveToTrash(listOf(scanned(f)))
        val entry = repo.getActiveEntriesSync().first()

        manager.restore(listOf(entry.id))

        assertFalse(fileRepo.getFileById(id)!!.isDeleted)
    }

    @Test
    fun recoveryAdoptsTrashFilesThatHaveNoRow() = runBlocking {
        trashRoot.mkdirs()
        val orphan = File(trashRoot, "Screenshot_lost.png").apply { writeText("lost") }

        val repaired = manager.recover()

        assertEquals(1, repaired)
        val entry = repo.getActiveEntriesSync().single()
        assertEquals(orphan.absolutePath, entry.trashPath)
        assertEquals("", entry.originalPath)
    }

    // ---- crash safety ------------------------------------------------------

    @Test
    fun journalRowExistsBeforeTheFileMoves() = runBlocking {
        val f = source("order.jpg")
        var entriesAtRename = -1
        val ops = FakeOps(onRename = {
            entriesAtRename = runBlocking { repo.getActiveEntriesSync().size }
        })
        val journaled = TrashManager(trashRoot, repo, notifier, ops) { 1_000L }

        journaled.moveToTrash(listOf(scanned(f)))

        assertEquals("the entry must be written before the rename", 1, entriesAtRename)
    }

    @Test
    fun whenTheJournalCannotBeWrittenTheFileStaysPut() = runBlocking {
        val f = source("nowrite.jpg")
        val broken = mockk<TrashRepository>(relaxed = true)
        coEvery { broken.insertEntry(any()) } throws IllegalStateException("db down")
        val guarded = TrashManager(trashRoot, broken, notifier) { 1_000L }

        val result = guarded.moveToTrash(listOf(scanned(f)))

        assertEquals(0, result.moved)
        assertEquals(1, result.failed)
        assertTrue("file must not move without a recovery breadcrumb", f.exists())
    }

    @Test
    fun failedMoveLeavesNoPhantomEntry() = runBlocking {
        val f = source("stuck.jpg")
        val ops = FakeOps(renameResult = false, copyResult = false)
        val failing = TrashManager(trashRoot, repo, notifier, ops) { 1_000L }

        val result = failing.moveToTrash(listOf(scanned(f)))

        assertEquals(0, result.moved)
        assertEquals(1, result.failed)
        assertTrue(f.exists())
        assertTrue(repo.getActiveEntriesSync().isEmpty())
        assertTrue(repo.getPendingEntriesSync().isEmpty())
    }

    @Test
    fun recoverCompletesAMoveThatFinishedOnDisk() = runBlocking {
        val original = File(tmp.root, "dir/g.jpg")
        val moved = journaledFile("g.jpg")
        val id = journalEntry(original, moved, TrashState.MOVING)

        val repaired = manager.recover()

        assertEquals(1, repaired)
        val entry = repo.getEntryById(id)!!
        assertEquals(TrashState.TRASHED, entry.state)
        assertTrue(moved.exists())
        assertEquals(1, notifier.moved.size)
    }

    @Test
    fun recoverDropsARowWhoseMoveNeverHappened() = runBlocking {
        val original = source("h.jpg")
        val neverMoved = File(trashRoot, "h.jpg")
        val id = journalEntry(original, neverMoved, TrashState.MOVING)

        manager.recover()

        assertNull(repo.getEntryById(id))
        assertTrue(original.exists())
    }

    @Test
    fun recoverRemovesOurCopyWhenTheSourceSurvived() = runBlocking {
        val original = source("i.jpg", "content")
        val copy = journaledFile("i.jpg", "content")
        val id = journalEntry(original, copy, TrashState.MOVING)

        manager.recover()

        assertNull(repo.getEntryById(id))
        assertTrue(original.exists())
        assertFalse("our partial copy must not linger", copy.exists())
    }

    @Test
    fun recoverFinishesAnInterruptedRestore() = runBlocking {
        val destination = File(tmp.root, "j.jpg").apply { writeText("restored") }
        val missingTrash = File(trashRoot, "j.jpg")
        val id = journalEntry(destination, missingTrash, TrashState.RESTORING, destination.path)

        manager.recover()

        val entry = repo.getEntryById(id)!!
        assertEquals(TrashState.RESTORED, entry.state)
        assertTrue(entry.isRestored)
        assertEquals(1, notifier.moved.size)
    }

    @Test
    fun recoverFinishesARestoreWhoseSourceDeleteWasLost() = runBlocking {
        val destination = File(tmp.root, "k.jpg").apply { writeText("restored") }
        val stillThere = journaledFile("k.jpg", "restored")
        val id = journalEntry(destination, stillThere, TrashState.RESTORING, destination.path)

        manager.recover()

        val entry = repo.getEntryById(id)!!
        assertEquals(TrashState.RESTORED, entry.state)
        assertTrue(destination.exists())
        assertFalse("the duplicate in trash must go", stillThere.exists())
    }

    @Test
    fun recoverRevertsARestoreThatNeverStarted() = runBlocking {
        val destination = File(tmp.root, "l.jpg")
        val stillThere = journaledFile("l.jpg")
        val id = journalEntry(destination, stillThere, TrashState.RESTORING, destination.path)

        manager.recover()

        assertEquals(TrashState.TRASHED, repo.getEntryById(id)!!.state)
        assertTrue(stillThere.exists())
    }

    @Test
    fun recoverMarksAPurgeCompleteWhenTheFileIsGone() = runBlocking {
        val gone = File(trashRoot, "m.jpg")
        val id = journalEntry(File(tmp.root, "m.jpg"), gone, TrashState.PURGING)

        manager.recover()

        val entry = repo.getEntryById(id)!!
        assertEquals(TrashState.PURGED, entry.state)
        assertTrue(entry.isPurged)
    }

    @Test
    fun recoverRevertsAPurgeWhoseDeleteFailed() = runBlocking {
        val stillThere = journaledFile("n.jpg")
        val id = journalEntry(File(tmp.root, "n.jpg"), stillThere, TrashState.PURGING)

        manager.recover()

        assertEquals(TrashState.TRASHED, repo.getEntryById(id)!!.state)
        assertTrue(stillThere.exists())
    }

    private fun journaledFile(name: String, content: String = "x"): File {
        trashRoot.mkdirs()
        return File(trashRoot, name).apply { writeText(content) }
    }

    private suspend fun scannedRow(file: File): Long = fileRepo.insertFile(
        ScannedFile(
            path = file.absolutePath,
            name = file.name,
            sizeBytes = 2,
            lastModifiedEpochMs = 5,
            mimeType = "image/jpeg",
            width = 1,
            height = 1,
            durationMs = null,
            scanSessionId = 1
        )
    )

    private suspend fun journalEntry(
        original: File,
        trash: File,
        state: String,
        pending: String? = null
    ): Long {
        trashRoot.mkdirs()
        return repo.insertEntry(
            TrashEntry(
                originalPath = original.absolutePath,
                trashPath = trash.absolutePath,
                name = trash.name,
                sizeBytes = 10,
                mimeType = "image/jpeg",
                trashedAt = 1,
                originalLastModified = 1,
                scanSessionId = 1,
                state = state,
                pendingPath = pending
            )
        )
    }

    private class FakeOps(
        var renameResult: Boolean = true,
        var copyResult: Boolean = true,
        var deleteResult: Boolean = true,
        var onRename: (() -> Unit)? = null
    ) : FileOps {
        override fun exists(file: File) = file.exists()
        override fun isFile(file: File) = file.isFile
        override fun length(file: File) = file.length()
        override fun rename(from: File, to: File): Boolean {
            onRename?.invoke()
            return renameResult && from.renameTo(to)
        }

        override fun copy(from: File, to: File) =
            copyResult && RealFileOps.copy(from, to)

        override fun delete(file: File) = deleteResult && file.delete()
    }
}