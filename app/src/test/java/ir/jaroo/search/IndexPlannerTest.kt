package ir.jaroo.search

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexPlannerTest {

    private var nextId = 1L

    private fun file(
        path: String,
        mime: String?,
        size: Long = 100_000,
        phash: Long? = null,
        deleted: Boolean = false
    ) = ScannedFile(
        id = nextId++,
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = mime,
        width = null,
        height = null,
        durationMs = null,
        perceptualHash = phash,
        scanSessionId = 1,
        isDeleted = deleted
    )

    @Test
    fun kindsAreDerivedFromMime() {
        assertEquals(IndexPlanner.KIND_PHOTO, IndexPlanner.kindOf("image/jpeg"))
        assertEquals(IndexPlanner.KIND_VIDEO, IndexPlanner.kindOf("video/mp4"))
        assertEquals(IndexPlanner.KIND_AUDIO, IndexPlanner.kindOf("audio/mpeg"))
        assertEquals(null, IndexPlanner.kindOf("application/pdf"))
        assertEquals(null, IndexPlanner.kindOf(null))
    }

    @Test
    fun nonMediaAndDeletedAndTinyFilesAreSkipped() {
        val files = listOf(
            file("/a.jpg", "image/jpeg", 100_000),
            file("/b.pdf", "application/pdf", 100_000),
            file("/c.jpg", "image/jpeg", 10),
            file("/d.jpg", "image/jpeg", 100_000, deleted = true)
        )
        val candidates = IndexPlanner.candidates(files, emptyMap())
        assertEquals(1, candidates.size)
        assertEquals("/a.jpg", candidates[0].path)
    }

    @Test
    fun alreadyIndexedFilesAreSkipped() {
        val files = listOf(file("/a.jpg", "image/jpeg"), file("/b.jpg", "image/jpeg"))
        val candidates = IndexPlanner.candidates(files, mapOf("/a.jpg" to (0L to 100_000L)))
        assertEquals(listOf("/b.jpg"), candidates.map { it.path })
    }

    @Test
    fun changedFileIsReindexed() {
        val files = listOf(file("/a.jpg", "image/jpeg"))
        val candidates = IndexPlanner.candidates(
            files,
            mapOf("/a.jpg" to (1L to 100_000L))
        )
        assertEquals(listOf("/a.jpg"), candidates.map { it.path })
    }

    @Test
    fun zeroHashImagesAreNotDeduped() {
        val files = listOf(
            file("/a.jpg", "image/jpeg", phash = 0L),
            file("/b.jpg", "image/jpeg", phash = 0L)
        )
        assertEquals(2, IndexPlanner.candidates(files, emptyMap()).size)
    }

    @Test
    fun photosComeBeforeVideosAndAudio() {
        val files = listOf(
            file("/song.mp3", "audio/mpeg"),
            file("/clip.mp4", "video/mp4"),
            file("/photo.jpg", "image/jpeg")
        )
        assertEquals(
            listOf(IndexPlanner.KIND_PHOTO, IndexPlanner.KIND_VIDEO, IndexPlanner.KIND_AUDIO),
            IndexPlanner.candidates(files, emptyMap()).map { it.kind }
        )
    }

    @Test
    fun nearIdenticalPhotosKeepLargestCopy() {
        val files = listOf(
            file("/small.jpg", "image/jpeg", size = 10_000, phash = 42L),
            file("/big.jpg", "image/jpeg", size = 90_000, phash = 42L)
        )
        val candidates = IndexPlanner.candidates(files, emptyMap())
        assertEquals(1, candidates.size)
        assertEquals("/big.jpg", candidates[0].path)
    }

    @Test
    fun perHashDedupeCanBeDisabled() {
        val files = listOf(
            file("/small.jpg", "image/jpeg", size = 10_000, phash = 42L),
            file("/big.jpg", "image/jpeg", size = 90_000, phash = 42L)
        )
        val candidates = IndexPlanner.candidates(files, emptyMap(), dedupeByPerceptualHash = false)
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { it.kind == IndexPlanner.KIND_PHOTO })
    }
}
