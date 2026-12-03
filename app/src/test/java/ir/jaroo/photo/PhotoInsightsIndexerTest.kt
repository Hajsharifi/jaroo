package ir.jaroo.photo

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
class PhotoInsightsIndexerTest {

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

    private fun photo(path: String, size: Long, modified: Long) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = modified,
        mimeType = "image/jpeg",
        kind = "PHOTO",
        width = 4000,
        height = 3000,
        durationMs = null,
        blurScore = 150.0,
        scanSessionId = 1
    )

    @Test
    fun buildsMetadataAndSkipsUnchangedFiles() = runBlocking {
        val sessionId = scanRepo.createSession(
            ScanSession(startedAt = 1, isCompleted = true)
        )
        fileRepo.insertFiles(
            listOf(
                photo("/a.jpg", 100, 10).copy(scanSessionId = sessionId),
                photo("/b.jpg", 200, 20).copy(scanSessionId = sessionId)
            )
        )

        var calls = 0
        val extractor = object : PhotoInsightsExtractor {
            override fun extract(file: ScannedFile): PhotoInsights {
                calls++
                return PhotoInsights(
                    dominantColors = listOf(0xFFFF0000.toInt()),
                    latitude = 35.0,
                    longitude = 51.0,
                    source = PhotoSource.CAMERA,
                    qualityScore = 80,
                    cameraMake = "Xiaomi"
                )
            }
        }
        val indexer = PhotoInsightsIndexer(fileRepo, scanRepo, db.photoMetadataDao(), extractor) { 1000L }

        val first = indexer.run()
        assertEquals(2, first.added)
        assertEquals(2, db.photoMetadataDao().count())

        val meta = db.photoMetadataDao().get("/a.jpg")!!
        assertEquals("CAMERA", meta.source)
        assertEquals(80, meta.qualityScore)
        assertEquals(35.0, meta.latitude!!, 0.001)
        assertEquals("#FF0000", meta.dominantColors)

        val second = indexer.run()
        assertEquals(0, second.added)
        assertEquals(2, calls)
    }
}
