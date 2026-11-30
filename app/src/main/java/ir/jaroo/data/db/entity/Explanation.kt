package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "explanations", indices = [androidx.room.Index("scanId", "tagName", "modelId")])
@Serializable
data class Explanation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanId: Long,
    val tagName: String,
    val modelId: String,                 // e.g., "gemma-3-1b-q4"
    val explanation: String,
    val priority: Int,                   // 1-5
    val generatedAt: Long = System.currentTimeMillis(),
    val tokenCount: Int = 0
)