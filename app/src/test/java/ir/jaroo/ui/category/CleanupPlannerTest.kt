package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupPlannerTest {

    private fun file(
        id: Long,
        path: String,
        size: Long = 100,
        hashFull: String? = null,
        phash: Long? = null
    ) = ScannedFile(
        id = id,
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = "image/jpeg",
        width = 100,
        height = 100,
        durationMs = null,
        hashFull = hashFull,
        perceptualHash = phash,
        scanSessionId = 1
    )

    @Test
    fun removesOnlyTheExtraExactCopy() {
        val files = listOf(
            file(1, "/a.jpg", hashFull = "same"),
            file(2, "/b.jpg", hashFull = "same"),
            file(3, "/c.jpg", hashFull = "other")
        )

        val plan = CleanupPlanner.build(files)

        assertEquals(setOf(2L), plan.ids)
        assertEquals(1, plan.groups)
        assertEquals(100L, plan.bytes)
        assertEquals(setOf("/a.jpg"), plan.keepPaths)
    }

    @Test
    fun overlappingExactAndNearGroupsCountEachFileOnce() {
        val files = listOf(
            file(1, "/a.jpg", size = 500, hashFull = "same", phash = 0L),
            file(2, "/b.jpg", size = 700, hashFull = "same", phash = 0L)
        )

        val plan = CleanupPlanner.build(files)

        assertEquals(1, plan.count)
        assertEquals(700L, plan.bytes)
    }

    @Test
    fun nearOnlyDuplicatesAreNotInTheAutomaticPlan() {
        val files = listOf(
            file(1, "/a.jpg", phash = 0L),
            file(2, "/b.jpg", phash = 2L)
        )

        assertTrue(CleanupPlanner.build(files).isEmpty)
    }

    @Test
    fun pinnedExtraCopyIsNotSuggestedForRemoval() {
        val files = listOf(
            file(1, "/a.jpg", hashFull = "same"),
            file(2, "/b.jpg", hashFull = "same")
        )

        val plan = CleanupPlanner.build(files, pinnedPaths = setOf("/b.jpg"))

        assertTrue(plan.isEmpty)
        assertEquals(0, plan.groups)
    }

    @Test
    fun noDuplicatesMeansAnEmptyPlan() {
        val files = listOf(file(1, "/a.jpg", hashFull = "one"), file(2, "/b.jpg", hashFull = "two"))
        assertTrue(CleanupPlanner.build(files).isEmpty)
    }
}
