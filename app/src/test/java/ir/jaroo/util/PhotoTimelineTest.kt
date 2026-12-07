package ir.jaroo.util

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoTimelineTest {

    private fun photo(epochMs: Long, bytes: Long = 100, kind: String = "PHOTO") = ScannedFile(
        path = "/p/$epochMs.jpg",
        name = "$epochMs.jpg",
        sizeBytes = bytes,
        lastModifiedEpochMs = epochMs,
        mimeType = "image/jpeg",
        kind = kind,
        width = 1,
        height = 1,
        durationMs = null,
        scanSessionId = 1
    )

    private fun epoch(year: Int, month: Int, day: Int): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, day, 12, 0, 0)
        return calendar.timeInMillis
    }

    @Test
    fun photosOfTheSameMonthAreOneBucket() {
        val buckets = PhotoTimeline.build(
            listOf(photo(epoch(2026, 12, 1)), photo(epoch(2026, 12, 20)))
        )

        assertEquals(1, buckets.size)
        assertEquals(2, buckets.first().count)
        assertEquals(200L, buckets.first().bytes)
    }

    @Test
    fun theNewestMonthComesFirst() {
        val buckets = PhotoTimeline.build(
            listOf(photo(epoch(2026, 1, 5)), photo(epoch(2026, 12, 5)))
        )

        // 2026-12-05 is Azar 1405, 2026-01-05 is Dey 1404.
        assertEquals(1405, buckets.first().year)
        assertEquals(9, buckets.first().month)
        assertEquals(1404, buckets.last().year)
        assertEquals(10, buckets.last().month)
    }

    @Test
    fun nonPhotosAreIgnored() {
        val buckets = PhotoTimeline.build(
            listOf(photo(epoch(2026, 12, 1)), photo(epoch(2026, 12, 2), kind = "VIDEO"))
        )

        assertEquals(1, buckets.first().count)
    }

    @Test
    fun deletedFilesAreIgnored() {
        val deleted = photo(epoch(2026, 12, 1)).copy(isDeleted = true)

        assertEquals(emptyList<MonthBucket>(), PhotoTimeline.build(listOf(deleted)))
    }

    @Test
    fun theTotalAddsUpEveryBucket() {
        val buckets = PhotoTimeline.build(
            listOf(photo(epoch(2026, 1, 5), 100), photo(epoch(2026, 12, 5), 250))
        )

        assertEquals(350L, PhotoTimeline.totalBytes(buckets))
    }

    @Test
    fun theBucketLabelIsAJalaliMonth() {
        val bucket = PhotoTimeline.build(listOf(photo(epoch(2026, 12, 5)))).first()

        assertEquals("آذر ۱۴۰۵", bucket.label)
    }
}
