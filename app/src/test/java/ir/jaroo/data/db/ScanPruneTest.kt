package ir.jaroo.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.EmptyFolder
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Old scan sessions must not accumulate: every rescan used to add a full set of rows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanPruneTest {

    private lateinit var db: JarooDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun pruningKeepsTheLatestTwoSessions() = runBlocking {
        val scans = ScanRepository(db)
        val files = FileRepository(db)

        val first = scans.createSession(ScanSession(startedAt = 1))
        val second = scans.createSession(ScanSession(startedAt = 2))
        val third = scans.createSession(ScanSession(startedAt = 3))
        files.insertFile(file(first, "/a.jpg"))
        files.insertFile(file(second, "/a.jpg"))
        files.insertFile(file(third, "/a.jpg"))
        scans.insertDuplicateGroups(
            listOf(
                DuplicateGroup(
                    hashFull = "h",
                    fileCount = 2,
                    totalSizeBytes = 10,
                    representativeFileId = 1,
                    scanSessionId = first
                )
            )
        )

        scans.pruneSessionsBefore(third - 1)

        assertNull(scans.getSessionById(first))
        assertTrue(files.getAllFilesBySession(first).isEmpty())
        assertEquals(0, scans.getDuplicateGroupsBySessionSync(first).size)
        assertEquals(1, files.getAllFilesBySession(second).size)
        assertEquals(1, files.getAllFilesBySession(third).size)
        assertNotNull(scans.getSessionById(third))
    }

    @Test
    fun pruningWithNoOlderSessionsChangesNothing() = runBlocking {
        val scans = ScanRepository(db)
        val files = FileRepository(db)
        val only = scans.createSession(ScanSession(startedAt = 1))
        files.insertFile(file(only, "/a.jpg"))

        scans.pruneSessionsBefore(only - 1)

        assertNotNull(scans.getSessionById(only))
        assertEquals(1, files.getAllFilesBySession(only).size)
    }


    @Test
    fun pruningRemovesEmptyFoldersOfOldSessions() = runBlocking {
        val scans = ScanRepository(db)
        val first = scans.createSession(ScanSession(startedAt = 1))
        val second = scans.createSession(ScanSession(startedAt = 2))
        db.emptyFolderDao().insert(EmptyFolder(path = "/old", name = "old", scanSessionId = first))
        db.emptyFolderDao().insert(EmptyFolder(path = "/new", name = "new", scanSessionId = second))

        scans.pruneSessionsBefore(second)

        assertEquals(1, db.emptyFolderDao().countBySession(second))
        assertEquals(0, db.emptyFolderDao().countBySession(first))
    }

    @Test
    fun keepsTenSessionRowsButOnlyTwoFileSets() = runBlocking {
        val scans = ScanRepository(db)
        val files = FileRepository(db)
        val ids = (1..12).map { scans.createSession(ScanSession(startedAt = it.toLong())) }
        ids.forEach { files.insertFile(file(it, "/a.jpg")) }

        scans.pruneSessions(ids.last(), keepSessions = 10, keepFileRows = 2)

        assertEquals(10, scans.getAllSessions().first().size)
        assertEquals(2, ids.count { files.getAllFilesBySession(it).isNotEmpty() })
        assertTrue(files.getAllFilesBySession(ids[10]).isNotEmpty())
        assertTrue(files.getAllFilesBySession(ids[11]).isNotEmpty())
    }

    private fun file(sessionId: Long, path: String) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = 10,
        lastModifiedEpochMs = 1,
        mimeType = "image/jpeg",
        width = null,
        height = null,
        durationMs = null,
        scanSessionId = sessionId
    )
}
