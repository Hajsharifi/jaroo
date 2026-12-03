package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.DocumentSummary

@Dao
interface DocumentSummaryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: DocumentSummary)

    @Query("SELECT * FROM document_summaries WHERE path = :path")
    suspend fun get(path: String): DocumentSummary?

    @Query("SELECT * FROM document_summaries")
    suspend fun all(): List<DocumentSummary>

    @Query("DELETE FROM document_summaries WHERE path = :path")
    suspend fun delete(path: String)

    @Query("DELETE FROM document_summaries")
    suspend fun clear()
}
