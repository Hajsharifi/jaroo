package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.FaceCluster

@Dao
interface FaceClusterDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cluster: FaceCluster)

    @Query("SELECT * FROM face_clusters")
    suspend fun all(): List<FaceCluster>

    @Query("SELECT name FROM face_clusters WHERE clusterId = :clusterId")
    suspend fun nameOf(clusterId: Int): String?

    @Query("DELETE FROM face_clusters WHERE clusterId = :clusterId")
    suspend fun delete(clusterId: Int)
}
