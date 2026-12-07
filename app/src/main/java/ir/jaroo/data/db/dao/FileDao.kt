package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.ScannedFile

@Dao
interface FileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(files: List<ScannedFile>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(file: ScannedFile): Long

    @Update
    suspend fun update(file: ScannedFile)

    @Query("SELECT * FROM scanned_files WHERE id = :id")
    suspend fun getById(id: Long): ScannedFile?

    @Query("SELECT * FROM scanned_files WHERE path = :path AND scanSessionId = :sessionId")
    suspend fun getByPathAndSession(path: String, sessionId: Long): ScannedFile?

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND isDeleted = 0 ORDER BY sizeBytes DESC")
    fun getBySession(sessionId: Long): Flow<List<ScannedFile>>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND kind = 'PHOTO' AND isDeleted = 0")
    suspend fun getPhotosBySession(sessionId: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND kind = 'PHOTO' AND isDeleted = 0")
    fun observePhotosBySession(sessionId: Long): kotlinx.coroutines.flow.Flow<List<ScannedFile>>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND isDeleted = 0")
    suspend fun getAllBySession(sessionId: Long): List<ScannedFile>

    @Query("SELECT sf.* FROM scanned_files sf INNER JOIN file_tag_cross_ref ftcr ON sf.id = ftcr.fileId WHERE ftcr.tagName = :tag AND sf.scanSessionId = :sessionId AND sf.isDeleted = 0 ORDER BY sf.sizeBytes DESC")
    suspend fun filesByTag(tag: String, sessionId: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND hashFull = :hash AND isDeleted = 0")
    suspend fun getByHash(hash: String, sessionId: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND perceptualHash = :phash AND isDeleted = 0")
    suspend fun getByPerceptualHash(phash: Long, sessionId: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND sizeBytes >= :minSize AND isDeleted = 0 ORDER BY sizeBytes DESC")
    suspend fun getLargeFiles(sessionId: Long, minSize: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND lastModifiedEpochMs < :cutoff AND isDeleted = 0 ORDER BY lastModifiedEpochMs ASC")
    suspend fun getOldFiles(sessionId: Long, cutoff: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND mimeType LIKE 'image/%' AND blurScore IS NOT NULL AND blurScore < :threshold AND isDeleted = 0")
    suspend fun getBlurryImages(sessionId: Long, threshold: Double): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND mimeType LIKE 'video/%' AND sizeBytes >= :minSize AND isDeleted = 0 ORDER BY sizeBytes DESC")
    suspend fun getLargeVideos(sessionId: Long, minSize: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND mimeType = 'application/vnd.android.package-archive' AND isDeleted = 0")
    suspend fun getApkFiles(sessionId: Long): List<ScannedFile>

    @Query("SELECT * FROM scanned_files WHERE scanSessionId = :sessionId AND path LIKE '%/Android/media/%' AND isDeleted = 0")
    suspend fun getOtherAppMedia(sessionId: Long): List<ScannedFile>

    @Query("SELECT COUNT(*) FROM scanned_files WHERE scanSessionId = :sessionId AND isDeleted = 0")
    suspend fun countBySession(sessionId: Long): Int

    @Query("SELECT SUM(sizeBytes) FROM scanned_files WHERE scanSessionId = :sessionId AND isDeleted = 0")
    suspend fun sumSizeBySession(sessionId: Long): Long?

    @Query("UPDATE scanned_files SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: Long, now: Long)

    @Query("UPDATE scanned_files SET isDeleted = 1, updatedAt = :now WHERE path = :path AND scanSessionId = :sessionId")
    suspend fun markDeletedByPath(path: String, sessionId: Long, now: Long)

    @Query("UPDATE scanned_files SET isDeleted = 0, updatedAt = :now WHERE path = :path AND isDeleted = 1")
    suspend fun markPresentByPath(path: String, now: Long)

    @Query("UPDATE scanned_files SET isDeleted = 1, updatedAt = :now WHERE scanSessionId = :sessionId")
    suspend fun markAllDeletedInSession(sessionId: Long, now: Long)

    @Query("DELETE FROM scanned_files WHERE scanSessionId < :oldestSessionId")
    suspend fun deleteOldSessions(oldestSessionId: Long)
}