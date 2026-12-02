package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.EmptyFolder

@Dao
interface EmptyFolderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<EmptyFolder>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: EmptyFolder): Long

    @Query("SELECT * FROM empty_folders WHERE scanSessionId = :sessionId ORDER BY path")
    suspend fun getBySession(sessionId: Long): List<EmptyFolder>

    @Query("SELECT COUNT(*) FROM empty_folders WHERE scanSessionId = :sessionId")
    suspend fun countBySession(sessionId: Long): Int

    @Query("DELETE FROM empty_folders WHERE scanSessionId = :sessionId")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM empty_folders WHERE scanSessionId < :cutoffId")
    suspend fun deleteBefore(cutoffId: Long)

    @Query("DELETE FROM empty_folders WHERE id = :id")
    suspend fun deleteById(id: Long)
}
