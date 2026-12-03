package ir.jaroo.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQualityTest {

    @Test
    fun sharpHighResolutionPhotoScoresHigh() {
        val score = PhotoQuality.score(blurScore = 200.0, width = 4000, height = 3000, sizeBytes = 4_000_000)
        assertTrue(score >= 90)
    }

    @Test
    fun blurrySmallPhotoScoresLow() {
        val score = PhotoQuality.score(blurScore = 5.0, width = 640, height = 480, sizeBytes = 50_000)
        assertTrue(score < 20)
    }

    @Test
    fun missingBlurIsNotTreatedAsSharp() {
        val score = PhotoQuality.score(blurScore = null, width = 4000, height = 3000, sizeBytes = 4_000_000)
        assertTrue(score < 60)
    }

    @Test
    fun scoreStaysInRange() {
        assertEquals(100, PhotoQuality.score(9999.0, 99999, 99999, 999_999_999))
        assertEquals(0, PhotoQuality.score(0.0, 0, 0, 0))
    }
}
