package ir.jaroo.scan

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.FileMeta
import ir.jaroo.scan.metadata.MediaMetadataReader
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
class TagRefilterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: JarooDatabase
    private lateinit var fileRepo: FileRepository
    private lateinit var scanRepo: ScanRepository
    private var sessionId: Long = 0

    private class NoopMetadata : MediaMetadataReader {
        override suspend fun read(path: String) = FileMeta(mimeType = "application/zip")
    }

    @Before
    fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileRepo = FileRepository(db)
        scanRepo = ScanRepository(db)
        sessionId = scanRepo.createSession(ScanSession(startedAt = 0))
    }

    @After
    fun tearDown() = db.close()

    private fun write(relative: String, size: Int): File {
        val f = File(tmp.root, relative)
        f.parentFile?.mkdirs()
        f.writeBytes(ByteArray(size) { 1 })
        return f
    }

    private fun scan(tagConfig: TagConfig) = runBlocking {
        val config = ScanConfig(rootPath = tmp.root.absolutePath, minFileSizeBytes = 0)
        ScanCoordinator(
            enumerator = FileEnumerator(config),
            config = config,
            tagConfig = tagConfig,
            fileRepository = fileRepo,
            scanRepository = scanRepo,
            metadataReader = NoopMetadata()
        ).scan(sessionId)
    }

    @Test
    fun changingThresholdRefiltersFromCacheWithoutRescan() = runBlocking {
        write("a.bin", 2_000)
        scan(TagConfig(largeFileBytes = 1_000_000))

        val before = fileRepo.getTagStatsForSession(sessionId, listOf("LARGE_FILE"))
        assertEquals(0, before.size)

        TagRefilter(fileRepo, scanRepo).refilter(sessionId, TagConfig(largeFileBytes = 1_000))

        val after = fileRepo.getTagStatsForSession(sessionId, listOf("LARGE_FILE"))
        assertEquals(1, after.size)
        assertEquals(1, after[0].count)
    }

    @Test
    fun refilterKeepsDuplicateTagsFromStoredHashes() = runBlocking {
        write("x.bin", 5_000)
        write("y.bin", 5_000)
        scan(TagConfig())

        TagRefilter(fileRepo, scanRepo).refilter(sessionId, TagConfig())

        val dup = fileRepo.getTagStatsForSession(sessionId, listOf("DUPLICATE_EXACT"))
        assertEquals(1, dup.size)
        assertEquals(2, dup[0].count)
    }
}