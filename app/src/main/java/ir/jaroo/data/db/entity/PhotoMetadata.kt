package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Per-photo facts that are too expensive to recompute on every screen:
 * dominant colours, EXIF location, source class and a quality score.
 *
 * Keyed by path (not file id) so it survives rescans; the indexer refreshes a
 * row when the file's size or modification time changes.
 */
@Entity(tableName = "photo_metadata")
data class PhotoMetadata(
    @PrimaryKey val path: String,
    val dominantColors: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: String? = null,
    val qualityScore: Int? = null,
    val cameraMake: String? = null,
    val sizeBytes: Long = 0,
    val modifiedEpochMs: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)
