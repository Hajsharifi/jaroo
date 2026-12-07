package ir.jaroo.util

import ir.jaroo.data.db.entity.ScannedFile

/** One month of photos, with how much space it takes. */
data class MonthBucket(
    val year: Int,
    val month: Int,
    val count: Int,
    val bytes: Long
) {
    val label: String
        get() = JalaliDate.monthLabel(year, month)
}

/**
 * Groups photos by Jalali month, newest first, so the user can see which month
 * filled the phone.
 */
object PhotoTimeline {

    fun build(files: List<ScannedFile>, kind: String = "PHOTO"): List<MonthBucket> =
        files
            .asSequence()
            .filter { it.kind == kind && !it.isDeleted && it.lastModifiedEpochMs > 0L }
            .groupBy { file ->
                val date = JalaliDate.fromEpochMs(file.lastModifiedEpochMs)
                date.year to date.month
            }
            .map { (key, group) ->
                MonthBucket(
                    year = key.first,
                    month = key.second,
                    count = group.size,
                    bytes = group.sumOf { it.sizeBytes }
                )
            }
            .sortedWith(compareByDescending<MonthBucket> { it.year }.thenByDescending { it.month })

    fun totalBytes(buckets: List<MonthBucket>): Long = buckets.sumOf { it.bytes }
}
