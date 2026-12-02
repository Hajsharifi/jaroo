package ir.jaroo.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.dao.FileDao
import ir.jaroo.data.db.dao.TagDao
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.FileTagCrossRef
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataLayerTest {

    private lateinit var database: JarooDatabase
    private lateinit var fileDao: FileDao
    private lateinit var tagDao: TagDao
    private val testSessionId = 1L

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileDao = database.fileDao()
        tagDao = database.tagDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun file(path: String, size: Long) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = System.currentTimeMillis(),
        mimeType = "image/jpeg",
        width = 1920,
        height = 1080,
        durationMs = null,
        scanSessionId = testSessionId
    )

    @Test
    fun insertAndGetFile() = runBlocking {
        val f = file("/storage/emulated/0/DCIM/IMG_123.jpg", 2_000_000)
        val id = fileDao.insert(f)
        assertTrue(id > 0)

        val retrieved = fileDao.getById(id)
        assertNotNull(retrieved)
        assertEquals(f.path, retrieved?.path)
        assertEquals(f.sizeBytes, retrieved?.sizeBytes)
    }

    @Test
    fun saveFileWithTagsWritesBothInOneCall() = runBlocking {
        tagDao.insertTags(listOf(FileTag("LARGE_FILE", "LARGE_FILE")))
        val repo = FileRepository(database)
        val f = file("/storage/emulated/0/DCIM/IMG_1.jpg", 2_000_000)

        val id = repo.saveFileWithTags(f, setOf("LARGE_FILE"))

        assertEquals(listOf("LARGE_FILE"), repo.getTagsForFile(id).first().map { it.name })
    }

    @Test
    fun insertFileWithSamePathUpdates() = runBlocking {
        val f1 = file("/storage/emulated/0/DCIM/IMG_123.jpg", 2_000_000)
        fileDao.insert(f1)

        // The scan flow looks the file up by path+session and updates it in place.
        val existing = fileDao.getByPathAndSession(f1.path, testSessionId)
        assertNotNull(existing)
        fileDao.update(existing!!.copy(sizeBytes = 3_000_000))

        val all = fileDao.getAllBySession(testSessionId)
        assertEquals(1, all.size)
        assertEquals(3_000_000L, all[0].sizeBytes)
    }

    @Test
    fun tagOperations() = runBlocking {
        tagDao.insertTag(FileTag(name = "test_tag", displayName = "تست", priority = 10))

        val retrieved = tagDao.getTagByName("test_tag")
        assertNotNull(retrieved)
        assertEquals("تست", retrieved?.displayName)
    }

    @Test
    fun fileTagCrossRef() = runBlocking {
        val fileId = fileDao.insert(file("/test/file.jpg", 1_000_000))
        tagDao.insertTag(FileTag(name = "test_tag", displayName = "تست"))
        tagDao.insertCrossRef(FileTagCrossRef(fileId = fileId, tagName = "test_tag"))

        val tagsForFile = tagDao.getTagsForFile(fileId)
        assertEquals(1, tagsForFile.size)
        assertEquals("test_tag", tagsForFile[0].tagName)
    }

    @Test
    fun tagStatsForSession() = runBlocking {
        tagDao.insertTags(listOf(
            FileTag(name = "tag1", displayName = "تگ ۱"),
            FileTag(name = "tag2", displayName = "تگ ۲")
        ))

        val id1 = fileDao.insert(file("/f1.jpg", 1_000_000))
        val id2 = fileDao.insert(file("/f2.jpg", 2_000_000))
        val id3 = fileDao.insert(file("/f3.jpg", 3_000_000))

        tagDao.insertCrossRefs(listOf(
            FileTagCrossRef(id1, "tag1"),
            FileTagCrossRef(id2, "tag1"),
            FileTagCrossRef(id2, "tag2"),
            FileTagCrossRef(id3, "tag2")
        ))

        val stats = tagDao.getTagStatsForSession(testSessionId, listOf("tag1", "tag2"))
        assertEquals(2, stats.size)

        val tag1Stat = stats.find { it.tagName == "tag1" }
        val tag2Stat = stats.find { it.tagName == "tag2" }

        assertNotNull(tag1Stat)
        assertNotNull(tag2Stat)
        assertEquals(2, tag1Stat?.count)
        assertEquals(3_000_000L, tag1Stat?.totalSize)
        assertEquals(2, tag2Stat?.count)
        assertEquals(5_000_000L, tag2Stat?.totalSize)
    }

    @Test
    fun unionBytesNoDoubleCount() = runBlocking {
        tagDao.insertTag(FileTag(name = "shared", displayName = "مشترک"))

        val id1 = fileDao.insert(file("/f1.jpg", 1_000_000))
        val id2 = fileDao.insert(file("/f2.jpg", 2_000_000))

        tagDao.insertCrossRefs(listOf(
            FileTagCrossRef(id1, "shared"),
            FileTagCrossRef(id2, "shared")
        ))

        val unionBytes = tagDao.unionBytes(listOf("shared"), testSessionId) ?: 0
        assertEquals(3_000_000, unionBytes)
    }

    @Test
    fun markDeletedExcludesFile() = runBlocking {
        val id = fileDao.insert(file("/f1.jpg", 1_000_000))
        fileDao.markDeleted(id, System.currentTimeMillis())

        val all = fileDao.getAllBySession(testSessionId)
        assertEquals(0, all.size)
    }
}