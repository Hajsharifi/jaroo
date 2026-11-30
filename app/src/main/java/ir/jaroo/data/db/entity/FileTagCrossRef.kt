package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.serialization.Serializable

@Entity(
    tableName = "file_tag_cross_ref",
    primaryKeys = ["fileId", "tagName"],
    foreignKeys = [
        ForeignKey(
            entity = ScannedFile::class,
            parentColumns = ["id"],
            childColumns = ["fileId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FileTag::class,
            parentColumns = ["name"],
            childColumns = ["tagName"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("fileId"), Index("tagName")]
)
@Serializable
data class FileTagCrossRef(
    val fileId: Long,
    val tagName: String
)