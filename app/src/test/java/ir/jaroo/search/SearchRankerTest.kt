package ir.jaroo.search

import ir.jaroo.data.db.entity.SemanticVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankerTest {

    private fun vector(vararg values: Float): SemanticVector = SemanticVector(
        fileId = values.first().toLong(),
        path = "/sdcard/${values.first()}.jpg",
        name = "${values.first()}.jpg",
        kind = "PHOTO",
        mimeType = "image/jpeg",
        sizeBytes = 1024,
        modifiedEpochMs = 0,
        vector = VectorCodec.encode(floatArrayOf(*values)),
        modelId = "test"
    )

    @Test
    fun codecRoundTrips() {
        val original = floatArrayOf(0.25f, -1.5f, 3f, 0f)
        val decoded = VectorCodec.decode(VectorCodec.encode(original))
        assertEquals(original.size, decoded.size)
        original.indices.forEach { assertEquals(original[it], decoded[it], 0.0001f) }
    }

    @Test
    fun closerVectorComesFirst() {
        val query = floatArrayOf(1f, 0f, 0f)
        val close = vector(1f, 0.1f, 0f).copy(path = "/a", name = "a")
        val far = vector(1f, 3f, 0f).copy(path = "/b", name = "b")
        val results = SearchRanker.rank(query, listOf(far, close))
        assertEquals(2, results.size)
        assertEquals("/a", results[0].item.path)
        assertTrue(results[0].score > results[1].score)
    }

    @Test
    fun kindFilterKeepsOnlyRequestedMedia() {
        val query = floatArrayOf(1f, 0f)
        val photo = vector(1f, 0f)
        val audio = vector(1f, 0f).copy(path = "/a.mp3", name = "a.mp3", kind = "AUDIO")
        val results = SearchRanker.rank(query, listOf(photo, audio), SearchKind.AUDIO)
        assertEquals(1, results.size)
        assertEquals("AUDIO", results[0].item.kind)
    }

    @Test
    fun belowThresholdIsDropped() {
        val query = floatArrayOf(1f, 0f)
        val opposite = vector(-1f, 0f)
        assertTrue(SearchRanker.rank(query, listOf(opposite), SearchKind.ALL, minScore = 0.1f).isEmpty())
    }

    @Test
    fun limitIsRespected() {
        val query = floatArrayOf(1f, 0f)
        val items = (1..10).map { i ->
            vector(1f, i / 100f).copy(path = "/p$i", name = "p$i")
        }
        assertEquals(3, SearchRanker.rank(query, items, SearchKind.ALL, limit = 3).size)
    }

    @Test
    fun emptyQueryIsEmptyResult() {
        assertTrue(SearchRanker.rank(FloatArray(0), listOf(vector(1f, 0f))).isEmpty())
    }

    @Test
    fun decodedRankingMatchesThePlainRanking() {
        val query = floatArrayOf(1f, 0f)
        val items = listOf(vector(1f, 0.1f), vector(1f, 2f))
        val decoded = items.map { DecodedVector(it, VectorCodec.decode(it.vector)) }

        val plain = SearchRanker.rank(query, items).map { it.item.path to it.score }
        val cached = SearchRanker.rankDecoded(query, decoded).map { it.item.path to it.score }

        assertEquals(plain, cached)
    }
}
