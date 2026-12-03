package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Test

class BestDuplicateTest {

    private fun file(id: Long, blur: Double?, width: Int, height: Int, size: Long) = ScannedFile(
        id = id,
        path = "/p$id.jpg",
        name = "p$id.jpg",
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = "image/jpeg",
        width = width,
        height = height,
        durationMs = null,
        blurScore = blur,
        scanSessionId = 1
    )

    @Test
    fun sharperHigherResolutionCopyWins() {
        val blurry = file(1, blur = 20.0, width = 1000, height = 1000, size = 500_000)
        val sharp = file(2, blur = 180.0, width = 4000, height = 3000, size = 3_000_000)

        assertEquals(2L, BestDuplicate.best(listOf(blurry, sharp))?.id)
    }

    @Test
    fun missingBlurDoesNotBeatAKnownSharpPhoto() {
        val unknown = file(1, blur = null, width = 4000, height = 3000, size = 3_000_000)
        val sharp = file(2, blur = 120.0, width = 4000, height = 3000, size = 3_000_000)

        assertEquals(2L, BestDuplicate.best(listOf(unknown, sharp))?.id)
    }
}
