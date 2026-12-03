package ir.jaroo.documents

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.JarooDatabase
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
class DocumentIndexerTest {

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
    fun indexesEveryChunk() = runBlocking {
        val embedder = object : MediaEmbedder {
            override val lastError: String? = null
            override val isReady: Boolean = true
            override suspend fun embedText(text: String): FloatArray? = floatArrayOf(1f, 0f)
            override suspend fun embedImage(imageBytes: ByteArray): FloatArray? = null
            override suspend fun embedAudio(audioBytes: ByteArray): FloatArray? = null
        }
        val indexer = DocumentIndexer(db.documentChunkDao(), embedder, "test-model")
        val text = (1..20).joinToString("\n\n") { "پاراگراف $it" }

        val stored = indexer.index("/a.txt", "a.txt", text)

        assertEquals(stored, db.documentChunkDao().count())
        assertEquals(stored, db.documentChunkDao().byPath("/a.txt").size)
    }
}
