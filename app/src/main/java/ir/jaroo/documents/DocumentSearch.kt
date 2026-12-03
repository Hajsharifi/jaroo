package ir.jaroo.documents

import ir.jaroo.ai.cosineSimilarity
import ir.jaroo.data.db.entity.DocumentChunk
import ir.jaroo.search.VectorCodec
import ir.jaroo.util.toPersianDigits

data class DocumentHit(
    val chunk: DocumentChunk,
    val score: Float
)

/** Cosine ranking over document chunks. */
object DocumentSearch {

    fun rank(
        query: FloatArray,
        chunks: List<DocumentChunk>,
        limit: Int = 5,
        minScore: Float = 0.15f
    ): List<DocumentHit> {
        if (query.isEmpty() || chunks.isEmpty()) return emptyList()
        return chunks.map { chunk ->
            DocumentHit(chunk, cosineSimilarity(query, VectorCodec.decode(chunk.vector)))
        }
            .filter { it.score >= minScore }
            .sortedByDescending { it.score }
            .take(limit.coerceAtLeast(1))
    }

    /** A short, readable citation for the answer. */
    fun citation(hit: DocumentHit): String =
        "${hit.chunk.name} · بخش ${(hit.chunk.chunkIndex + 1).toPersianDigits()}"
}
