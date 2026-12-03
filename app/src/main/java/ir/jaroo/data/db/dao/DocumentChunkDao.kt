package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.DocumentChunk

@Dao
interface DocumentChunkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chunks: List<DocumentChunk>)

    @Query("SELECT * FROM document_chunks")
    suspend fun all(): List<DocumentChunk>

    @Query("SELECT * FROM document_chunks WHERE path = :path ORDER BY chunkIndex")
    suspend fun byPath(path: String): List<DocumentChunk>

    @Query("SELECT COUNT(*) FROM document_chunks")
    suspend fun count(): Int

    @Query("DELETE FROM document_chunks WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM document_chunks")
    suspend fun clear()
}
