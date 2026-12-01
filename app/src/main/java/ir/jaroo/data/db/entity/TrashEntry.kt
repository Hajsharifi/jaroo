package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "trash_entries", indices = [androidx.room.Index("originalPath")])
@Serializable
data class TrashEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalPath: String,
    val trashPath: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val trashedAt: Long = System.currentTimeMillis(),
    val originalLastModified: Long,
    val scanSessionId: Long? = null,
    val isRestored: Boolean = false,
    val restoredAt: Long? = null,
    val isPurged: Boolean = false,
    val purgedAt: Long? = null,
    /** Journal state; see [TrashState]. */
    @androidx.room.ColumnInfo(defaultValue = "TRASHED")
    val state: String = TrashState.TRASHED,
    /** Destination of an in-flight restore, recorded before the file moves. */
    val pendingPath: String? = null
)