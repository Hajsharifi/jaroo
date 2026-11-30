package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "duplicate_groups")
@Serializable
data class DuplicateGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hashFull: String,              // SHA-256 of all files in group
    val fileCount: Int,
    val totalSizeBytes: Long,
    val representativeFileId: Long,    // one file from the group to show
    val scanSessionId: Long,
    val createdAt: Long = System.currentTimeMillis()
)