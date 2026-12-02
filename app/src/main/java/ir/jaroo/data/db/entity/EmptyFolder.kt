package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A directory that contains no file at all (hidden files count as content).
 *
 * The scanner stores the topmost empty directory only, so deleting one cannot
 * leave stale child rows behind. Unlike files, an empty folder has nothing to
 * restore; the UI asks for explicit confirmation before its permanent removal.
 */
@Entity(
    tableName = "empty_folders",
    indices = [Index(value = ["scanSessionId", "path"], unique = true)]
)
data class EmptyFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val scanSessionId: Long,
    val discoveredAt: Long = System.currentTimeMillis()
)
