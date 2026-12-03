package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.FaceSample

@Dao
interface FaceSampleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(samples: List<FaceSample>)

    @Query("SELECT * FROM face_samples")
    suspend fun all(): List<FaceSample>

    @Query("SELECT * FROM face_samples WHERE path = :path")
    suspend fun byPath(path: String): List<FaceSample>

    @Query("SELECT COUNT(*) FROM face_samples")
    suspend fun count(): Int

    @Query("UPDATE face_samples SET clusterId = :clusterId WHERE id = :id")
    suspend fun setCluster(id: Long, clusterId: Int)

    @Query("DELETE FROM face_samples WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM face_samples")
    suspend fun clear()
}
