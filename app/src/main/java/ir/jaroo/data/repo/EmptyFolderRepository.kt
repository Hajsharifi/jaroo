package ir.jaroo.data.repo

import androidx.room.withTransaction
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.EmptyFolder
import java.io.File

/**
 * Stores the empty directories found by one scan session.
 *
 * Replacing is transactional and scoped to the session, so a rescan either
 * commits a complete new list or leaves the previous one untouched.
 */
class EmptyFolderRepository(private val database: JarooDatabase) {

    private val dao = database.emptyFolderDao()

    suspend fun replaceForSession(
        sessionId: Long,
        paths: List<String>,
        now: Long = System.currentTimeMillis()
    ) {
        database.withTransaction {
            dao.deleteForSession(sessionId)
            if (paths.isNotEmpty()) {
                dao.insertAll(
                    paths.map { path ->
                        EmptyFolder(
                            path = path,
                            name = File(path).name,
                            scanSessionId = sessionId,
                            discoveredAt = now
                        )
                    }
                )
            }
        }
    }

    suspend fun getBySession(sessionId: Long): List<EmptyFolder> =
        dao.getBySession(sessionId)

    suspend fun countBySession(sessionId: Long): Int =
        dao.countBySession(sessionId)

    suspend fun delete(id: Long) = dao.deleteById(id)
}
