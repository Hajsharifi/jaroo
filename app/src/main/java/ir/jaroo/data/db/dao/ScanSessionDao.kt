package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.ScanSession

@Dao
interface ScanSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: ScanSession): Long

    @Update
    suspend fun update(session: ScanSession)

    @Query("SELECT * FROM scan_sessions ORDER BY startedAt DESC")
    fun getAll(): Flow<List<ScanSession>>

    @Query("SELECT * FROM scan_sessions ORDER BY startedAt DESC LIMIT 1")
    suspend fun latest(): ScanSession?

    @Query("SELECT * FROM scan_sessions WHERE id = :id")
    suspend fun getById(id: Long): ScanSession?

    @Query("SELECT * FROM scan_sessions ORDER BY startedAt DESC LIMIT 1 OFFSET 1")
    suspend fun previous(): ScanSession?

    @Query("SELECT * FROM scan_sessions WHERE isCompleted = 0 AND isCancelled = 0 ORDER BY startedAt DESC LIMIT 1")
    suspend fun getInProgress(): ScanSession?

    @Query("UPDATE scan_sessions SET completedAt = :completedAt, filesSeen = :filesSeen, bytesScanned = :bytesScanned, isCompleted = :completed, isCancelled = :cancelled, errorMessage = :error WHERE id = :id")
    suspend fun updateProgress(
        id: Long,
        completedAt: Long?,
        filesSeen: Int,
        bytesScanned: Long,
        completed: Boolean,
        cancelled: Boolean,
        error: String?
    )

    @Query("DELETE FROM scan_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM scan_sessions WHERE startedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM scan_sessions WHERE id < :cutoffId")
    suspend fun deleteBefore(cutoffId: Long)
}