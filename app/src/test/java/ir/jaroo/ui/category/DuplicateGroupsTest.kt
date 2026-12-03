package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateGroupsTest {

    private fun file(
        id: Long,
        path: String,
        size: Long = 100_000,
        hashFull: String? = null,
        phash: Long? = null,
        width: Int? = 100,
        height: Int? = 100,
        blur: Double? = null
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
        blurScore = blur,
        scanSessionId = 1
    )

    @Test
    fun exactGroupsKeepTheGalleryCopy() {
        val files = listOf(
            file(1, "/sdcard/DCIM/a.jpg", hashFull = "same"),
            file(2, "/sdcard/Android/media/com.app/a.jpg", hashFull = "same"),
            file(3, "/sdcard/DCIM/b.jpg", hashFull = "other")
        )

        val groups = DuplicateGroups.build(files, FileCategory.DUPLICATE_EXACT.name)

        assertEquals(1, groups.size)
        assertEquals(2, groups.single().members.size)
        assertEquals(1L, groups.single().keepId)
        assertEquals(200_000L, groups.single().bytes)
    }

    @Test
    fun nearGroupsKeepTheLargerFrame() {
        val files = listOf(
            file(1, "/a.jpg", size = 10_000, phash = 0L, width = 640, height = 480),
            file(2, "/b.jpg", size = 90_000, phash = 2L, width = 4000, height = 3000),
            file(3, "/c.jpg", size = 90_000, phash = 0xFFFFL, width = 4000, height = 3000)
        )

        val groups = DuplicateGroups.build(files, FileCategory.DUPLICATE_NEAR.name)

        assertEquals(1, groups.size)
        assertEquals(2L, groups.single().keepId)
        assertTrue(groups.single().members.any { it.id == 1L })
    }

    @Test
    fun nearGroupsPreferTheSharperCopy() {
        val files = listOf(
            file(1, "/a.jpg", size = 90_000, phash = 0L, width = 4000, height = 3000, blur = 10.0),
            file(2, "/b.jpg", size = 90_000, phash = 2L, width = 4000, height = 3000, blur = 200.0)
        )

        val groups = DuplicateGroups.build(files, FileCategory.DUPLICATE_NEAR.name)

        assertEquals(2L, groups.single().keepId)
    }

    @Test
    fun nonDuplicateCategoriesHaveNoGroups() {
        val files = listOf(file(1, "/a.jpg", hashFull = "same"), file(2, "/b.jpg", hashFull = "same"))
        assertTrue(DuplicateGroups.build(files, FileCategory.LARGE_FILE.name).isEmpty())
    }

    @Test
    fun singleCopiesAreNotAGroup() {
        val files = listOf(file(1, "/a.jpg", hashFull = "one"), file(2, "/b.jpg", hashFull = "two"))
        assertTrue(DuplicateGroups.build(files, FileCategory.DUPLICATE_EXACT.name).isEmpty())
    }
}
