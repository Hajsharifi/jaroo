package ir.jaroo.documents

import ir.jaroo.data.db.entity.DocumentChunk
import ir.jaroo.search.VectorCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentSearchTest {

    private fun chunk(id: Long, name: String, vector: FloatArray) = DocumentChunk(
        id = id,
        path = "/$name",
        name = name,
        chunkIndex = 0,
        text = "text",
        vector = VectorCodec.encode(vector),
        modelId = "test"
    )

    @Test
    fun ranksTheClosestChunkFirst() {
        val hits = DocumentSearch.rank(
            query = floatArrayOf(1f, 0f),
            chunks = listOf(
                chunk(1, "b.txt", floatArrayOf(0f, 1f)),
                chunk(2, "a.txt", floatArrayOf(1f, 0f))
            )
        )

        assertEquals("a.txt", hits.first().chunk.name)
    }

    @Test
    fun citationIncludesNameAndPart() {
        val hit = DocumentHit(chunk(1, "a.txt", floatArrayOf(1f, 0f)), 0.9f)
        assertEquals("a.txt · بخش ۱", DocumentSearch.citation(hit))
    }
}
