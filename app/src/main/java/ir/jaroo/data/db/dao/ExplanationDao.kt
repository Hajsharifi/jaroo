package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.Explanation

@Dao
interface ExplanationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(explanation: Explanation): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(explanations: List<Explanation>)

    @Query("SELECT * FROM explanations WHERE scanId = :scanId AND tagName = :tagName AND modelId = :modelId")
    suspend fun get(scanId: Long, tagName: String, modelId: String): Explanation?

    @Query("SELECT * FROM explanations WHERE scanId = :scanId AND modelId = :modelId")
    suspend fun getAllForScan(scanId: Long, modelId: String): List<Explanation>

    @Query("SELECT * FROM explanations WHERE scanId = :scanId AND modelId = :modelId")
    fun getAllForScanFlow(scanId: Long, modelId: String): Flow<List<Explanation>>

    @Query("DELETE FROM explanations WHERE scanId = :scanId")
    suspend fun deleteByScan(scanId: Long)

    @Query("DELETE FROM explanations WHERE generatedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}