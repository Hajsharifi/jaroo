package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One detected face and its embedding, keyed by photo path + face index. */
@Entity(
    tableName = "face_samples",
    indices = [Index("path"), Index("clusterId")]
)
data class FaceSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val faceIndex: Int,
    val vector: ByteArray,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val clusterId: Int = -1,
    val updatedAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FaceSample) return false
        return id == other.id && path == other.path && faceIndex == other.faceIndex
    }

    override fun hashCode(): Int = 31 * path.hashCode() + faceIndex
}
