package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.DuplicateGroup

@Dao
interface DuplicateGroupDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(groups: List<DuplicateGroup>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(group: DuplicateGroup): Long

    @Query("SELECT * FROM duplicate_groups WHERE scanSessionId = :sessionId ORDER BY totalSizeBytes DESC")
    fun getBySession(sessionId: Long): Flow<List<DuplicateGroup>>

    @Query("SELECT * FROM duplicate_groups WHERE scanSessionId = :sessionId ORDER BY totalSizeBytes DESC")
    suspend fun getBySessionSync(sessionId: Long): List<DuplicateGroup>

    @Query("SELECT * FROM duplicate_groups WHERE id = :id")
    suspend fun getById(id: Long): DuplicateGroup?

    @Query("SELECT COUNT(*) FROM duplicate_groups WHERE scanSessionId = :sessionId")
    suspend fun countBySession(sessionId: Long): Int

    @Query("SELECT SUM(totalSizeBytes) FROM duplicate_groups WHERE scanSessionId = :sessionId")
    suspend fun sumSizeBySession(sessionId: Long): Long?

    @Query("DELETE FROM duplicate_groups WHERE scanSessionId < :cutoffId")
    suspend fun deleteOlderThan(cutoffId: Long)

    @Query("DELETE FROM duplicate_groups WHERE scanSessionId = :sessionId")
    suspend fun deleteBySession(sessionId: Long)
}