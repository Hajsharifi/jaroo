package ir.jaroo.photo

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.JarooDatabase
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
class FaceClusteringIndexerTest {

    private lateinit var db: JarooDatabase
    private lateinit var fileRepo: FileRepository
    private lateinit var scanRepo: ScanRepository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileRepo = FileRepository(db)
        scanRepo = ScanRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun storesDetectedFacesAndAssignsACluster() = runBlocking {
        val sessionId = scanRepo.createSession(ScanSession(startedAt = 1, isCompleted = true))
        fileRepo.insertFiles(
            listOf(
                ScannedFile(
                    path = "/a.jpg",
                    name = "a.jpg",
                    sizeBytes = 100,
                    lastModifiedEpochMs = 1,
                    mimeType = "image/jpeg",
                    kind = "PHOTO",
                    width = 100,
                    height = 100,
                    durationMs = null,
                    scanSessionId = sessionId
                )
            )
        )

        val detector = object : FaceDetectorProvider {
            override fun detect(path: String): List<DetectedFace> =
                listOf(DetectedFace(1, 2, 30, 40, ByteArray(1)))
        }
        val embedder = object : MediaEmbedder {
            override val lastError: String? = null
            override val isReady: Boolean = true
            override suspend fun embedText(text: String): FloatArray? = null
            override suspend fun embedImage(imageBytes: ByteArray): FloatArray? =
                floatArrayOf(1f, 0f)
            override suspend fun embedAudio(audioBytes: ByteArray): FloatArray? = null
        }

        val indexer = FaceClusteringIndexer(
            fileRepository = fileRepo,
            scanRepository = scanRepo,
            faceDao = db.faceSampleDao(),
            detector = detector,
            embedder = embedder
        )

        val summary = indexer.run()

        assertEquals(1, summary.faces)
        assertEquals(1, summary.clusters)
        val sample = db.faceSampleDao().all().single()
        assertTrue(sample.clusterId >= 0)
        assertEquals("/a.jpg", sample.path)
    }
}
