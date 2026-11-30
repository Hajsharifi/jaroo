package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "file_tags")
@Serializable
data class FileTag(
    @PrimaryKey val name: String,           // e.g., "duplicate_exact", "old_screenshot", "large_file"
    val displayName: String,                // Persian display name
    val priority: Int = 0,                  // higher = more important
    val isWarning: Boolean = false,         // e.g., other app media
    val description: String? = null
)