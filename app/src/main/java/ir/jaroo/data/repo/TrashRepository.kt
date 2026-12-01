package ir.jaroo.data.repo

import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.TrashEntry
import kotlinx.coroutines.flow.Flow

class TrashRepository constructor(
    private val database: JarooDatabase
) {
    private val trashDao = database.trashDao()

    /**
     * Marking the scan row keeps the file out of its recommendation category
     * after it moves: categories read the scan, not the trash folder.
     */
    private val fileDao = database.fileDao()

    suspend fun insertEntry(entry: TrashEntry): Long = trashDao.insert(entry)

    suspend fun insertEntries(entries: List<TrashEntry>) = trashDao.insertAll(entries)

    suspend fun updateEntry(entry: TrashEntry) = trashDao.update(entry)

    fun getActiveEntries(): Flow<List<TrashEntry>> = trashDao.getAllActive()

    suspend fun getActiveEntriesSync(): List<TrashEntry> = trashDao.getAllActiveSync()

    suspend fun getEntryById(id: Long): TrashEntry? = trashDao.getById(id)

    suspend fun getEntryByOriginalPath(path: String): TrashEntry? = trashDao.getByOriginalPath(path)

    suspend fun countActive(): Int = trashDao.countActive()

    suspend fun sumActiveSize(): Long = trashDao.sumActiveSize() ?: 0

    suspend fun sumPurgedSize(): Long = trashDao.sumPurgedSize() ?: 0

    suspend fun markRestored(id: Long, now: Long) = trashDao.markRestored(id, now)

    suspend fun markPurged(id: Long, now: Long) = trashDao.markPurged(id, now)

    suspend fun markMultiplePurged(ids: List<Long>, now: Long) = trashDao.markMultiplePurged(ids, now)

    suspend fun markTrashed(id: Long) = trashDao.markTrashed(id)

    suspend fun markRestoring(id: Long, destination: String) = trashDao.markRestoring(id, destination)

    suspend fun markPurging(id: Long) = trashDao.markPurging(id)

    suspend fun getPendingEntriesSync(): List<TrashEntry> = trashDao.getPendingSync()

    suspend fun deleteEntry(id: Long) = trashDao.deleteById(id)

    suspend fun allTrashPaths(): List<String> = trashDao.allTrashPaths()

    suspend fun markScannedFileDeleted(path: String, sessionId: Long, now: Long) =
        fileDao.markDeletedByPath(path, sessionId, now)

    suspend fun markScannedFilePresent(path: String, now: Long) =
        fileDao.markPresentByPath(path, now)

    suspend fun deleteOldPurged(cutoff: Long) = trashDao.deleteOldPurged(cutoff)

    suspend fun deleteOldRestored(cutoff: Long) = trashDao.deleteOldRestored(cutoff)
}