package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One media item's embedding. The vector is a BLOB of little-endian float32
 * values, stored at 256 dimensions so a 20,000-item gallery stays around 20 MB.
 */
@Entity(
    tableName = "semantic_vectors",
    indices = [Index(value = ["path"], unique = true)]
)
data class SemanticVector(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileId: Long,
    val path: String,
    val name: String,
    val kind: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val modifiedEpochMs: Long,
    val vector: ByteArray,
    val modelId: String,
    val indexedAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SemanticVector) return false
        return id == other.id && path == other.path && modelId == other.modelId
    }

    override fun hashCode(): Int = 31 * path.hashCode() + modelId.hashCode()
}

/** Bookkeeping for the index: which model built it and how wide a vector is. */
@Entity(tableName = "semantic_meta")
data class SemanticMeta(
    @PrimaryKey val id: Int = 1,
    val modelId: String,
    val dimension: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
