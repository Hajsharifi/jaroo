package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.TrashEntry

@Dao
interface TrashDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TrashEntry>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TrashEntry): Long

    @Update
    suspend fun update(entry: TrashEntry)

    @Query("SELECT * FROM trash_entries WHERE isPurged = 0 AND isRestored = 0 ORDER BY trashedAt DESC")
    fun getAllActive(): Flow<List<TrashEntry>>

    @Query("SELECT * FROM trash_entries WHERE isPurged = 0 AND isRestored = 0 ORDER BY trashedAt DESC")
    suspend fun getAllActiveSync(): List<TrashEntry>

    @Query("SELECT * FROM trash_entries WHERE id = :id")
    suspend fun getById(id: Long): TrashEntry?

    @Query("SELECT * FROM trash_entries WHERE originalPath = :path AND isPurged = 0 AND isRestored = 0")
    suspend fun getByOriginalPath(path: String): TrashEntry?

    @Query("SELECT COUNT(*) FROM trash_entries WHERE isPurged = 0 AND isRestored = 0")
    suspend fun countActive(): Int

    @Query("SELECT SUM(sizeBytes) FROM trash_entries WHERE isPurged = 0 AND isRestored = 0")
    suspend fun sumActiveSize(): Long?

    @Query("SELECT SUM(sizeBytes) FROM trash_entries WHERE isPurged = 1")
    suspend fun sumPurgedSize(): Long?

    @Query("UPDATE trash_entries SET isRestored = 1, restoredAt = :now, state = 'RESTORED', pendingPath = NULL WHERE id = :id")
    suspend fun markRestored(id: Long, now: Long)

    @Query("UPDATE trash_entries SET isPurged = 1, purgedAt = :now, state = 'PURGED' WHERE id = :id")
    suspend fun markPurged(id: Long, now: Long)

    @Query("UPDATE trash_entries SET isPurged = 1, purgedAt = :now, state = 'PURGED' WHERE id IN (:ids)")
    suspend fun markMultiplePurged(ids: List<Long>, now: Long)

    @Query("UPDATE trash_entries SET state = 'TRASHED', pendingPath = NULL WHERE id = :id")
    suspend fun markTrashed(id: Long)

    @Query("UPDATE trash_entries SET state = 'RESTORING', pendingPath = :destination WHERE id = :id")
    suspend fun markRestoring(id: Long, destination: String)

    @Query("UPDATE trash_entries SET state = 'PURGING' WHERE id = :id")
    suspend fun markPurging(id: Long)

    @Query("SELECT * FROM trash_entries WHERE state IN ('MOVING', 'RESTORING', 'PURGING')")
    suspend fun getPendingSync(): List<TrashEntry>

    @Query("DELETE FROM trash_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT trashPath FROM trash_entries")
    suspend fun allTrashPaths(): List<String>

    @Query("DELETE FROM trash_entries WHERE isPurged = 1 AND purgedAt < :cutoff")
    suspend fun deleteOldPurged(cutoff: Long)

    @Query("DELETE FROM trash_entries WHERE isRestored = 1 AND restoredAt < :cutoff")
    suspend fun deleteOldRestored(cutoff: Long)
}