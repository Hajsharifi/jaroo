package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "chat_messages", indices = [androidx.room.Index("timestamp")])
@Serializable
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,                    // "user" | "assistant" | "system"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val scanSessionId: Long? = null,     // associated scan session
    val toolCalls: String? = null,       // JSON of tool calls
    val toolResults: String? = null      // JSON of tool results
)