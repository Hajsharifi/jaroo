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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhotoTaggingIndexerTest {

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

    private fun photo(path: String, sessionId: Long) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = 100,
        lastModifiedEpochMs = 1,
        mimeType = "image/jpeg",
        kind = "PHOTO",
        width = 100,
        height = 100,
        durationMs = null,
        scanSessionId = sessionId
    )

    @Test
    fun tagsAPhotoWithTheClosestLabel() = runBlocking {
        val sessionId = scanRepo.createSession(ScanSession(startedAt = 1, isCompleted = true))
        fileRepo.insertFiles(listOf(photo("/a.jpg", sessionId)))

        val embedder = object : MediaEmbedder {
            override val lastError: String? = null
            override val isReady: Boolean = true
            override suspend fun embedText(text: String): FloatArray? = when {
                text.contains("beach") -> floatArrayOf(1f, 0f)
                text.contains("food") -> floatArrayOf(0f, 1f)
                else -> floatArrayOf(0f, 0f)
            }
            override suspend fun embedImage(imageBytes: ByteArray): FloatArray? =
                floatArrayOf(1f, 0f)
            override suspend fun embedAudio(audioBytes: ByteArray): FloatArray? = null
        }

        val indexer = PhotoTaggingIndexer(
            fileRepository = fileRepo,
            scanRepository = scanRepo,
            tagDao = db.photoTagDao(),
            embedder = embedder,
            labels = mapOf(
                "a photo of a beach" to "ساحل",
                "a photo of food" to "غذا"
            ),
            threshold = 0.5f,
            imageBytes = { ByteArray(1) }
        )

        val summary = indexer.run()

        assertEquals(1, summary.tagged)
        assertEquals(listOf("ساحل"), db.photoTagDao().forPath("/a.jpg").map { it.tag })
    }
}
