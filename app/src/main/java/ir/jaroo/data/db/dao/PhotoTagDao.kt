package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.PhotoTag

@Dao
interface PhotoTagDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tags: List<PhotoTag>)

    @Query("SELECT * FROM photo_tags WHERE path = :path ORDER BY score DESC")
    suspend fun forPath(path: String): List<PhotoTag>

    @Query("SELECT DISTINCT tag FROM photo_tags ORDER BY tag")
    suspend fun allTags(): List<String>

    @Query("SELECT path FROM photo_tags WHERE tag = :tag ORDER BY score DESC")
    suspend fun pathsForTag(tag: String): List<String>

    @Query("DELETE FROM photo_tags WHERE path = :path")
    suspend fun deleteForPath(path: String)

    @Query("DELETE FROM photo_tags")
    suspend fun clear()

    @Query("SELECT tag, COUNT(*) as count FROM photo_tags GROUP BY tag ORDER BY count DESC")
    suspend fun tagCounts(): List<TagCount>

    @Query("SELECT COUNT(DISTINCT path) FROM photo_tags")
    suspend fun countDistinctPaths(): Int

    data class TagCount(val tag: String, val count: Int)
}
