package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.FileTagCrossRef
import ir.jaroo.data.db.entity.ScannedFile

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: FileTag)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTags(tags: List<FileTag>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(crossRef: FileTagCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(crossRefs: List<FileTagCrossRef>)

    @Query("SELECT * FROM file_tags ORDER BY priority DESC")
    fun getAllTags(): Flow<List<FileTag>>

    @Query("SELECT * FROM file_tags WHERE name = :name")
    suspend fun getTagByName(name: String): FileTag?

    @Query("SELECT * FROM file_tag_cross_ref WHERE fileId = :fileId")
    suspend fun getTagsForFile(fileId: Long): List<FileTagCrossRef>

    @Query("SELECT * FROM file_tag_cross_ref WHERE tagName = :tagName")
    suspend fun getFilesForTag(tagName: String): List<FileTagCrossRef>

    @Transaction
    @Query("SELECT ft.* FROM file_tags ft JOIN file_tag_cross_ref ftcr ON ft.name = ftcr.tagName WHERE ftcr.fileId = :fileId ORDER BY ft.priority DESC")
    fun getTagDetailsForFile(fileId: Long): Flow<List<FileTag>>

    @Query("SELECT tagName, COUNT(*) as count, SUM(sf.sizeBytes) as totalSize FROM file_tag_cross_ref ftcr JOIN scanned_files sf ON ftcr.fileId = sf.id WHERE ftcr.tagName IN (:tags) AND sf.scanSessionId = :sessionId AND sf.isDeleted = 0 GROUP BY tagName")
    suspend fun getTagStatsForSession(sessionId: Long, tags: List<String>): List<TagStats>

    @Query("SELECT tagName, COUNT(*) as count, SUM(sf.sizeBytes) as totalSize FROM file_tag_cross_ref ftcr JOIN scanned_files sf ON ftcr.fileId = sf.id WHERE sf.scanSessionId = :sessionId AND sf.isDeleted = 0 GROUP BY tagName")
    suspend fun getAllTagStatsForSession(sessionId: Long): List<TagStats>

    @Query("SELECT tagName, COUNT(*) as count FROM file_tag_cross_ref ftcr JOIN scanned_files sf ON ftcr.fileId = sf.id WHERE sf.scanSessionId = :sessionId AND sf.isDeleted = 0 GROUP BY tagName")
    suspend fun getAllTagCountsForSession(sessionId: Long): List<TagCount>

    @Query("SELECT SUM(DISTINCT sf.sizeBytes) FROM file_tag_cross_ref ftcr JOIN scanned_files sf ON ftcr.fileId = sf.id WHERE ftcr.tagName IN (:tags) AND sf.scanSessionId = :sessionId AND sf.isDeleted = 0")
    suspend fun unionBytes(tags: List<String>, sessionId: Long): Long?

    @Query("DELETE FROM file_tag_cross_ref WHERE fileId = :fileId")
    suspend fun deleteCrossRefsForFile(fileId: Long)

    @Query("DELETE FROM file_tag_cross_ref WHERE tagName = :tagName")
    suspend fun deleteCrossRefsForTag(tagName: String)

    data class TagStats(
        val tagName: String,
        val count: Int,
        val totalSize: Long
    )

    data class TagCount(
        val tagName: String,
        val count: Int
    )
}