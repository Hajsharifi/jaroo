package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.PhotoMetadata

@Dao
interface PhotoMetadataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: PhotoMetadata)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PhotoMetadata>)

    @Query("SELECT * FROM photo_metadata WHERE path = :path")
    suspend fun get(path: String): PhotoMetadata?

    @Query("SELECT * FROM photo_metadata")
    suspend fun all(): List<PhotoMetadata>

    @Query("SELECT * FROM photo_metadata WHERE source = :source")
    suspend fun bySource(source: String): List<PhotoMetadata>

    @Query("SELECT COUNT(*) FROM photo_metadata")
    suspend fun count(): Int

    @Query("DELETE FROM photo_metadata WHERE path = :path")
    suspend fun delete(path: String)

    @Query("DELETE FROM photo_metadata")
    suspend fun clear()
}
