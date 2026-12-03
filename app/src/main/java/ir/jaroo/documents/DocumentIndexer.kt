package ir.jaroo.documents

import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.dao.DocumentChunkDao
import ir.jaroo.data.db.entity.DocumentChunk
import ir.jaroo.search.VectorCodec

/** Chunks a document, embeds each chunk and stores it for local retrieval. */
class DocumentIndexer(
    private val chunkDao: DocumentChunkDao,
    private val embedder: MediaEmbedder,
    private val modelId: String
) {

    suspend fun index(path: String, name: String, text: String): Int {
        val chunks = DocumentChunker.chunk(text)
        chunkDao.deleteByPath(path)
        var stored = 0
        for ((index, chunk) in chunks.withIndex()) {
            val vector = embedder.embedText(chunk) ?: continue
            chunkDao.upsertAll(
                listOf(
                    DocumentChunk(
                        path = path,
                        name = name,
                        chunkIndex = index,
                        text = chunk,
                        vector = VectorCodec.encode(vector),
                        modelId = modelId
                    )
                )
            )
            stored++
        }
        return stored
    }
}
