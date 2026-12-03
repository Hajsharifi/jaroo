package ir.jaroo.search

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.SemanticVector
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
class SemanticDaoSummaryTest {

    private lateinit var db: JarooDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun summaryOmitsVectorsAndCountsKinds() = runBlocking {
        val dao = db.semanticDao()
        dao.upsert(vector("/a.jpg", "PHOTO"))
        dao.upsert(vector("/b.mp4", "VIDEO"))

        val items = dao.summaryAll()
        assertEquals(2, items.size)
        assertEquals("PHOTO", items.single { it.path == "/a.jpg" }.kind)

        val counts = dao.countsByKind().associate { it.kind to it.count }
        assertEquals(1, counts["PHOTO"])
        assertEquals(1, counts["VIDEO"])
    }

    @Test
    fun summaryPageRespectsLimitAndOffset() = runBlocking {
        val dao = db.semanticDao()
        (1..3).forEach { dao.upsert(vector("/p$it.jpg", "PHOTO")) }

        assertEquals(2, dao.summaryPage(2, 0).size)
        assertEquals(1, dao.summaryPage(2, 2).size)
    }

    @Test
    fun nonPhotoVectorsCanBeRemoved() = runBlocking {
        val dao = db.semanticDao()
        dao.upsert(vector("/a.jpg", "PHOTO"))
        dao.upsert(vector("/b.mp4", "VIDEO"))

        dao.deleteNonPhoto()

        assertEquals(1, dao.count())
        assertEquals(1, dao.countByKind("PHOTO"))
    }

    @Test
    fun removingOneVectorLeavesTheOthers() = runBlocking {
        val dao = db.semanticDao()
        dao.upsert(vector("/a.jpg", "PHOTO"))
        dao.upsert(vector("/b.mp4", "VIDEO"))

        dao.deleteByPath("/a.jpg")

        assertEquals(1, dao.count())
        assertEquals("/b.mp4", dao.summaryAll().single().path)
    }

    private fun vector(path: String, kind: String) = SemanticVector(
        fileId = 1,
        path = path,
        name = path.substringAfterLast('/'),
        kind = kind,
        mimeType = if (kind == "PHOTO") "image/jpeg" else "video/mp4",
        sizeBytes = 10,
        modifiedEpochMs = 1,
        vector = ByteArray(8),
        modelId = "model"
    )
}
