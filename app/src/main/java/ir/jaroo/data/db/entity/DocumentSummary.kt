package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A cached summary of one document. */
@Entity(tableName = "document_summaries")
data class DocumentSummary(
    @PrimaryKey val path: String,
    val summary: String,
    val modelId: String,
    val updatedAt: Long = System.currentTimeMillis()
)
