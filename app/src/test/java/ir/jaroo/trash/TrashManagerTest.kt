package ir.jaroo.trash

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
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
        trashRoot = File(tmp.root, "trash")
        manager = TrashManager(trashRoot, repo, notifier) { 1_000L }
    }

    @After
    fun tearDown() = db.close()

    private fun scanned(path: File, size: Long = 10) = ScannedFile(
        path = path.absolutePath,
        name = path.name,
        sizeBytes = size,
        lastModifiedEpochMs = 5,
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

        val entries = repo.getActiveEntriesSync()
        assertEquals(1, entries.size)
        assertTrue(File(entries[0].trashPath).exists())
        assertEquals(1, notifier.moved.size)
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
        manager.moveToTrash(listOf(scanned(a, 100), scanned(b, 200)))

        val result = manager.empty()

        assertEquals(2, result.purged)
        assertEquals(300L, result.freedBytes)
        assertTrue(repo.getActiveEntriesSync().isEmpty())
        assertTrue(trashRoot.listFiles().isNullOrEmpty())
        assertEquals(2, notifier.deleted.size)
    }

    @Test
    fun samePathIsOnlyMovedOnce() = runBlocking {
        val f = source("f.jpg")
        val entry = scanned(f)

        val result = manager.moveToTrash(listOf(entry, entry))

        assertEquals(1, result.moved)
        assertEquals(1, repo.getActiveEntriesSync().size)
    }
}