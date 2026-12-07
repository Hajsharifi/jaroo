package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A user-given name for a face cluster. Clusters without a row stay unnamed. */
@Entity(tableName = "face_clusters")
data class FaceCluster(
    @PrimaryKey val clusterId: Int,
    val name: String,
    val updatedAt: Long = System.currentTimeMillis()
)
