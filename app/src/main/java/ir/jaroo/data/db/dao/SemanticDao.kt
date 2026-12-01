package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.jaroo.data.db.entity.SemanticMeta
import ir.jaroo.data.db.entity.SemanticVector

@Dao
interface SemanticDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(vector: SemanticVector)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: SemanticMeta)

    @Query("SELECT * FROM semantic_vectors WHERE path = :path")
    suspend fun getByPath(path: String): SemanticVector?

    @Query("SELECT * FROM semantic_vectors")
    suspend fun all(): List<SemanticVector>

    @Query("SELECT COUNT(*) FROM semantic_vectors")
    suspend fun count(): Int

    @Query("SELECT path FROM semantic_vectors WHERE modelId = :modelId")
    suspend fun indexedPaths(modelId: String): List<String>

    @Query("SELECT * FROM semantic_meta WHERE id = 1")
    suspend fun meta(): SemanticMeta?

    @Query("DELETE FROM semantic_vectors")
    suspend fun clear()

    @Query("DELETE FROM semantic_vectors WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM semantic_vectors WHERE path NOT IN (SELECT path FROM scanned_files WHERE isDeleted = 0)")
    suspend fun pruneMissing()

    @Query("DELETE FROM semantic_vectors WHERE modelId != :modelId")
    suspend fun deleteOtherModels(modelId: String)
}
