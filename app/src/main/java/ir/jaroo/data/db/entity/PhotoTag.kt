package ir.jaroo.data.db.entity

import androidx.room.Entity
import androidx.room.Index

/** One zero-shot label for a photo, with the cosine score that produced it. */
@Entity(
    tableName = "photo_tags",
    primaryKeys = ["path", "tag"],
    indices = [Index("tag")]
)
data class PhotoTag(
    val path: String,
    val tag: String,
    val score: Float
)
