package ir.jaroo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ir.jaroo.data.db.entity.ChatMessage

@Dao
interface ChatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<ChatMessage>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessage): Long

    @Query("SELECT * FROM chat_messages WHERE scanSessionId = :sessionId ORDER BY timestamp ASC")
    fun getBySession(sessionId: Long): Flow<List<ChatMessage>>

    @Query("SELECT * FROM chat_messages WHERE scanSessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getBySessionSync(sessionId: Long): List<ChatMessage>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<ChatMessage>

    @Query("DELETE FROM chat_messages WHERE scanSessionId = :sessionId")
    suspend fun deleteBySession(sessionId: Long)

    @Query("DELETE FROM chat_messages WHERE timestamp < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}