package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateAdvisorTest {

    private fun file(
        id: Long,
        path: String,
        size: Long = 100_000,
        hashFull: String? = null,
        phash: Long? = null,
        width: Int? = 100,
        height: Int? = 100
    ) = ScannedFile(
        id = id,
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = "image/jpeg",
        width = width,
        height = height,
        durationMs = null,
        hashFull = hashFull,
        perceptualHash = phash,
        scanSessionId = 1
    )

    @Test
    fun exactDuplicatesKeepTheGalleryCopy() {
        val files = listOf(
            file(1, "/sdcard/DCIM/a.jpg", hashFull = "same"),
            file(2, "/sdcard/Android/media/com.app/a.jpg", hashFull = "same"),
            file(3, "/sdcard/DCIM/b.jpg", hashFull = "other")
        )
        val advice = DuplicateAdvisor.advise(files, FileCategory.DUPLICATE_EXACT.name)
        assertEquals(setOf(1L), advice.keepIds)
        assertEquals(setOf(2L), advice.suggestedDeleteIds)
    }

    @Test
    fun nearDuplicatesKeepTheHigherResolutionCopy() {
        val files = listOf(
            file(1, "/sdcard/DCIM/a.jpg", size = 10_000, phash = 0L, width = 640, height = 480),
            file(2, "/sdcard/DCIM/b.jpg", size = 90_000, phash = 2L, width = 4000, height = 3000),
            file(3, "/sdcard/DCIM/c.jpg", size = 90_000, phash = 0xFFFFL, width = 4000, height = 3000)
        )
        val advice = DuplicateAdvisor.advise(files, FileCategory.DUPLICATE_NEAR.name)
        assertTrue(2L in advice.keepIds)
        assertEquals(setOf(1L), advice.suggestedDeleteIds)
        assertTrue(3L !in advice.suggestedDeleteIds)
    }

    @Test
    fun unrelatedCategoriesGetNoAdvice() {
        val files = listOf(file(1, "/a.jpg", hashFull = "same"), file(2, "/b.jpg", hashFull = "same"))
        val advice = DuplicateAdvisor.advise(files, FileCategory.LARGE_FILE.name)
        assertTrue(advice.keepIds.isEmpty())
        assertTrue(advice.suggestedDeleteIds.isEmpty())
    }

    @Test
    fun singleFileGroupsAreIgnored() {
        val files = listOf(file(1, "/a.jpg", hashFull = "only"), file(2, "/b.jpg", hashFull = "other"))
        val advice = DuplicateAdvisor.advise(files, FileCategory.DUPLICATE_EXACT.name)
        assertTrue(advice.suggestedDeleteIds.isEmpty())
    }
}
