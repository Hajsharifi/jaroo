package ir.jaroo.search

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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SemanticIndexerBatchTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: JarooDatabase
    private lateinit var fileRepo: FileRepository
    private lateinit var scanRepo: ScanRepository
    private var sessionId: Long = 0L

    private class FakeEmbedder : MediaEmbedder {
        override val lastError: String? = null
        override val isReady: Boolean = true

        override suspend fun embedText(text: String): FloatArray = FloatArray(4) { 1f }
        override suspend fun embedImage(imageBytes: ByteArray): FloatArray = FloatArray(4) { 1f }
        override suspend fun embedAudio(audioBytes: ByteArray): FloatArray = FloatArray(4) { 1f }
    }

    @Before
    fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileRepo = FileRepository(db)
        scanRepo = ScanRepository(db)
        sessionId = scanRepo.createSession(ScanSession(startedAt = 1))

        repeat(5) { index ->
            val file = File(tmp.root, "p$index.jpg")
            file.writeBytes(ByteArray(8192) { 1 })
            fileRepo.insertFile(
                ScannedFile(
                    path = file.absolutePath,
                    name = file.name,
                    sizeBytes = 8192,
                    lastModifiedEpochMs = 1,
                    mimeType = "image/jpeg",
                    width = 1,
                    height = 1,
                    durationMs = null,
                    scanSessionId = sessionId
                )
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun limitsEachRunAndReportsWhatIsLeft() = runBlocking {
        val indexer = SemanticIndexer(fileRepo, scanRepo, db.semanticDao(), FakeEmbedder())

        val first = indexer.run("model", 4, limit = 2)
        assertEquals(2, first.added)
        assertEquals(3, first.remaining)
        assertEquals(2, db.semanticDao().count())

        val second = indexer.run("model", 4, limit = 2)
        assertEquals(2, second.added)
        assertEquals(1, second.remaining)
        assertEquals(4, db.semanticDao().count())

        val third = indexer.run("model", 4, limit = 2)
        assertEquals(1, third.added)
        assertEquals(0, third.remaining)
        assertEquals(5, db.semanticDao().count())
    }

    @Test
    fun zeroMeansEverything() = runBlocking {
        val indexer = SemanticIndexer(fileRepo, scanRepo, db.semanticDao(), FakeEmbedder())

        val summary = indexer.run("model", 4, limit = 0)

        assertEquals(5, summary.added)
        assertEquals(0, summary.remaining)
    }
}
