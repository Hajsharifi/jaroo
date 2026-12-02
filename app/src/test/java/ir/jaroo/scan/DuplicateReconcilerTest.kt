package ir.jaroo.scan

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DuplicateReconcilerTest {

    private lateinit var db: JarooDatabase
    private lateinit var fileRepo: FileRepository
    private lateinit var scanRepo: ScanRepository
    private lateinit var reconciler: DuplicateReconciler
    private var sessionId: Long = 0L

    @Before
    fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileRepo = FileRepository(db)
        scanRepo = ScanRepository(db)
        reconciler = DuplicateReconciler(fileRepo, scanRepo)
        sessionId = scanRepo.createSession(ScanSession(startedAt = 1))
        fileRepo.insertTags(
            listOf(
                FileTag("DUPLICATE_EXACT", "DUPLICATE_EXACT"),
                FileTag("DUPLICATE_NEAR", "DUPLICATE_NEAR"),
                FileTag("LARGE_FILE", "LARGE_FILE")
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun deletingOneCopyRemovesTheTagFromTheLeftoverAndItsGroup() = runBlocking {
        val first = insert("/a.jpg", hashFull = "same")
        val second = insert("/b.jpg", hashFull = "same")
        insert("/c.jpg", hashFull = "other")
        fileRepo.setTagRefs(first, setOf("DUPLICATE_EXACT", "LARGE_FILE"))
        fileRepo.setTagRefs(second, setOf("DUPLICATE_EXACT", "LARGE_FILE"))
        scanRepo.insertDuplicateGroups(
            listOf(
                DuplicateGroup(
                    hashFull = "same",
                    fileCount = 2,
                    totalSizeBytes = 20,
                    representativeFileId = first,
                    scanSessionId = sessionId
                )
            )
        )

        db.fileDao().markDeleted(first, now = 1)
        reconciler.reconcile(sessionId)

        assertTrue(fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).isEmpty())
        assertTrue(fileRepo.filesByTag("LARGE_FILE", sessionId).any { it.id == second })
        assertEquals(0, scanRepo.countDuplicateGroupsBySession(sessionId))
    }

    @Test
    fun restoringACopyPutsItBackInTheGroup() = runBlocking {
        val first = insert("/a.jpg", hashFull = "same")
        val second = insert("/b.jpg", hashFull = "same")
        fileRepo.setTagRefs(first, setOf("DUPLICATE_EXACT"))
        fileRepo.setTagRefs(second, setOf("DUPLICATE_EXACT"))
        db.fileDao().markDeleted(first, now = 1)
        reconciler.reconcile(sessionId)
        assertTrue(fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).isEmpty())

        db.fileDao().markPresentByPath("/a.jpg", now = 2)
        reconciler.reconcile(sessionId)

        assertEquals(2, fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).size)
        assertEquals(1, scanRepo.countDuplicateGroupsBySession(sessionId))
    }

    @Test
    fun nearDuplicateTagFollowsPerceptualClusters() = runBlocking {
        val first = insert("/p1.jpg", perceptualHash = 0L)
        val second = insert("/p2.jpg", perceptualHash = 0L)
        fileRepo.setTagRefs(first, setOf("DUPLICATE_NEAR"))
        fileRepo.setTagRefs(second, setOf("DUPLICATE_NEAR"))

        db.fileDao().markDeleted(first, now = 1)
        reconciler.reconcile(sessionId)

        assertTrue(fileRepo.filesByTag("DUPLICATE_NEAR", sessionId).isEmpty())
    }

    private suspend fun insert(
        path: String,
        hashFull: String? = null,
        perceptualHash: Long? = null
    ): Long = fileRepo.insertFile(
        ScannedFile(
            path = path,
            name = path.substringAfterLast('/'),
            sizeBytes = 10,
            lastModifiedEpochMs = 1,
            mimeType = "image/jpeg",
            width = null,
            height = null,
            durationMs = null,
            hashFull = hashFull,
            perceptualHash = perceptualHash,
            scanSessionId = sessionId
        )
    )
}
