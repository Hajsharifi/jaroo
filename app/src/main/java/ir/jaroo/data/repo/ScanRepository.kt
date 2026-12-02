package ir.jaroo.data.repo

import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.db.entity.DuplicateGroup
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class ScanRepository constructor(
    private val database: JarooDatabase
) {
    private val sessionDao = database.scanSessionDao()
    private val duplicateGroupDao = database.duplicateGroupDao()

    suspend fun createSession(session: ScanSession): Long = sessionDao.insert(session)

    suspend fun updateSession(session: ScanSession) = sessionDao.update(session)

    suspend fun updateSessionProgress(
        id: Long,
        completedAt: Long?,
        filesSeen: Int,
        bytesScanned: Long,
        completed: Boolean,
        cancelled: Boolean,
        error: String?
    ) = sessionDao.updateProgress(id, completedAt, filesSeen, bytesScanned, completed, cancelled, error)

    fun getAllSessions(): Flow<List<ScanSession>> = sessionDao.getAll()

    suspend fun getLatestSession(): ScanSession? = sessionDao.latest()

    /** The session right before the latest one, used by the “what changed” view. */
    suspend fun getPreviousSession(): ScanSession? = sessionDao.previous()

    suspend fun getSessionById(id: Long): ScanSession? = sessionDao.getById(id)

    suspend fun getInProgressSession(): ScanSession? = sessionDao.getInProgress()

    suspend fun deleteSession(id: Long) = sessionDao.delete(id)

    suspend fun deleteOldSessions(cutoff: Long) = sessionDao.deleteOlderThan(cutoff)

    /**
     * Drops whole scan sessions older than [cutoffId]. Every screen reads the
     * latest session, so keeping the previous one is enough for a resume view,
     * and the scanned_files table no longer grows with every rescan.
     */
    suspend fun pruneSessionsBefore(cutoffId: Long) {
        if (cutoffId <= 0) return
        database.withTransaction {
            database.fileDao().deleteOldSessions(cutoffId)
            duplicateGroupDao.deleteOlderThan(cutoffId)
            database.emptyFolderDao().deleteBefore(cutoffId)
            sessionDao.deleteBefore(cutoffId)
        }
    }

    /**
     * Keeps the last [keepSessions] session rows for the storage trend, but
     * only the last [keepFileRows] sessions' file rows. Older sessions keep
     * their byte totals without keeping tens of thousands of file rows.
     */
    suspend fun pruneSessions(
        currentSessionId: Long,
        keepSessions: Int = 10,
        keepFileRows: Int = 2
    ) {
        if (currentSessionId <= 0) return
        val sessionCutoff = currentSessionId - (keepSessions - 1).coerceAtLeast(1)
        val fileCutoff = currentSessionId - (keepFileRows - 1).coerceAtLeast(1)
        database.withTransaction {
            database.fileDao().deleteOldSessions(fileCutoff)
            duplicateGroupDao.deleteOlderThan(fileCutoff)
            database.emptyFolderDao().deleteBefore(fileCutoff)
            sessionDao.deleteBefore(sessionCutoff)
        }
    }

    // Duplicate groups
    suspend fun insertDuplicateGroups(groups: List<DuplicateGroup>) = duplicateGroupDao.insertAll(groups)

    fun getDuplicateGroupsBySession(sessionId: Long): Flow<List<DuplicateGroup>> =
        duplicateGroupDao.getBySession(sessionId)

    suspend fun getDuplicateGroupsBySessionSync(sessionId: Long): List<DuplicateGroup> =
        duplicateGroupDao.getBySessionSync(sessionId)

    suspend fun getDuplicateGroupById(id: Long): DuplicateGroup? = duplicateGroupDao.getById(id)

    suspend fun countDuplicateGroupsBySession(sessionId: Long): Int = duplicateGroupDao.countBySession(sessionId)

    suspend fun sumDuplicateSizeBySession(sessionId: Long): Long = duplicateGroupDao.sumSizeBySession(sessionId) ?: 0

    suspend fun deleteDuplicateGroupsBySession(sessionId: Long) = duplicateGroupDao.deleteBySession(sessionId)
}