package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "scanned_files")
@Serializable
data class ScannedFile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long,
    val mimeType: String?,
    /** [FileKind] name; null only for rows written before database version 4. */
    val kind: String? = null,
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val hashPrefix: String? = null,      // first 64KB hash
    val hashFull: String? = null,        // full SHA-256
    val perceptualHash: Long? = null,    // dHash for images
    val blurScore: Double? = null,       // Laplacian variance
    val scanSessionId: Long,
    val isDeleted: Boolean = false,      // file deleted externally
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)