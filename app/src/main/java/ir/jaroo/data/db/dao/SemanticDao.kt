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

    @Query("SELECT COUNT(*) FROM semantic_vectors WHERE kind = :kind")
    suspend fun countByKind(kind: String): Int

    @Query("SELECT path, modifiedEpochMs, sizeBytes FROM semantic_vectors WHERE modelId = :modelId")
    suspend fun indexedItems(modelId: String): List<IndexedItem>

    @Query("SELECT * FROM semantic_meta WHERE id = 1")
    suspend fun meta(): SemanticMeta?

    @Query("DELETE FROM semantic_vectors")
    suspend fun clear()

    @Query("DELETE FROM semantic_vectors WHERE path = :path")
    suspend fun deleteByPath(path: String)

    /** Drops old video/audio vectors after semantic search became photos-only. */
    @Query("DELETE FROM semantic_vectors WHERE kind != 'PHOTO'")
    suspend fun deleteNonPhoto()

    @Query("DELETE FROM semantic_vectors WHERE path NOT IN (SELECT path FROM scanned_files WHERE isDeleted = 0)")
    suspend fun pruneMissing()

    @Query("DELETE FROM semantic_vectors WHERE modelId != :modelId")
    suspend fun deleteOtherModels(modelId: String)

    /**
     * Lightweight rows for the index browser. The `vector` BLOB is deliberately
     * excluded: a gallery-sized index would otherwise load tens of megabytes of
     * floats just to draw a list.
     */
    @Query(
        "SELECT id, fileId, path, name, kind, mimeType, sizeBytes, indexedAt " +
            "FROM semantic_vectors ORDER BY indexedAt DESC"
    )
    suspend fun summaryAll(): List<IndexItem>

    @Query(
        "SELECT id, fileId, path, name, kind, mimeType, sizeBytes, indexedAt " +
            "FROM semantic_vectors ORDER BY indexedAt DESC LIMIT :limit OFFSET :offset"
    )
    suspend fun summaryPage(limit: Int, offset: Int): List<IndexItem>

    @Query(
        "SELECT id, fileId, path, name, kind, mimeType, sizeBytes, indexedAt " +
            "FROM semantic_vectors WHERE kind = :kind " +
            "ORDER BY indexedAt DESC LIMIT :limit OFFSET :offset"
    )
    suspend fun summaryPageByKind(kind: String, limit: Int, offset: Int): List<IndexItem>

    @Query("SELECT kind, COUNT(*) AS count FROM semantic_vectors GROUP BY kind")
    suspend fun countsByKind(): List<KindCount>

    data class IndexItem(
        val id: Long,
        val fileId: Long,
        val path: String,
        val name: String,
        val kind: String,
        val mimeType: String?,
        val sizeBytes: Long,
        val indexedAt: Long
    )

    data class KindCount(
        val kind: String,
        val count: Int
    )

    data class IndexedItem(
        val path: String,
        val modifiedEpochMs: Long,
        val sizeBytes: Long
    )
}
