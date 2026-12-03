package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One text chunk of a document and its embedding, for local RAG. */
@Entity(
    tableName = "document_chunks",
    indices = [Index("path"), Index("chunkIndex")]
)
data class DocumentChunk(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val chunkIndex: Int,
    val text: String,
    val vector: ByteArray,
    val modelId: String,
    val indexedAt: Long = System.currentTimeMillis()
)
