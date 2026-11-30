package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "scan_sessions")
@Serializable
data class ScanSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val completedAt: Long? = null,
    val filesSeen: Int = 0,
    val bytesScanned: Long = 0,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val configSnapshot: String? = null,  // JSON of ScanConfig
    val errorMessage: String? = null
)