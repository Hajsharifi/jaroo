package ir.jaroo.search

import ir.jaroo.data.db.entity.SemanticVector
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class VectorCacheTest {

    private fun vector(path: String, indexedAt: Long = 1) = SemanticVector(
        fileId = 1,
        path = path,
        name = path.substringAfterLast('/'),
        kind = "PHOTO",
        mimeType = "image/jpeg",
        sizeBytes = 10,
        modifiedEpochMs = 1,
        vector = VectorCodec.encode(floatArrayOf(1f, 0f)),
        modelId = "model",
        indexedAt = indexedAt
    )

    @Test
    fun reusesTheSameDecodedListForAnUnchangedIndex() {
        val cache = VectorCache()
        val items = listOf(vector("/a.jpg"), vector("/b.jpg"))

        val first = cache.get(items)
        val second = cache.get(items)

        assertSame(first, second)
        assertEquals(2, first.size)
    }

    @Test
    fun rebuildsWhenAVectorIsReindexed() {
        val cache = VectorCache()
        val first = cache.get(listOf(vector("/a.jpg", indexedAt = 1)))
        val second = cache.get(listOf(vector("/a.jpg", indexedAt = 2)))

        assertNotSame(first, second)
        assertEquals(2L, second.single().item.indexedAt)
    }

    @Test
    fun invalidateForcesADecode() {
        val cache = VectorCache()
        val items = listOf(vector("/a.jpg"))
        val first = cache.get(items)

        cache.invalidate()

        assertNotSame(first, cache.get(items))
    }

    @Test
    fun decodedValuesMatchTheCodec() {
        val cache = VectorCache()
        val decoded = cache.get(listOf(vector("/a.jpg"))).single()

        assertArrayEquals(floatArrayOf(1f, 0f), decoded.vector, 0.001f)
    }
}
