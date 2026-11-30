package ir.jaroo.scan.detect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BlurDetectorTest {

    private fun checkerboard(width: Int, height: Int, cell: Int = 4): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val on = ((x / cell) + (y / cell)) % 2 == 0
                val v = if (on) 255 else 0
                pixels[y * width + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return pixels
    }

    private fun uniform(width: Int, height: Int, v: Int = 128): IntArray =
        IntArray(width * height) { (0xFF shl 24) or (v shl 16) or (v shl 8) or v }

    @Test
    fun sharpCheckerboardHasHighScore() {
        val score = BlurDetector.score(checkerboard(64, 64), 64, 64)
        assertTrue("expected high score, got $score", score > 1000.0)
    }

    @Test
    fun uniformImageHasZeroScore() {
        val score = BlurDetector.score(uniform(64, 64), 64, 64)
        assertTrue(abs(score) < 0.0001)
    }

    @Test
    fun thresholdDecision() {
        val sharp = BlurDetector.score(checkerboard(64, 64), 64, 64)
        val flat = BlurDetector.score(uniform(64, 64), 64, 64)

        assertFalse(BlurDetector.isBlurry(sharp, threshold = 100.0))
        assertTrue(BlurDetector.isBlurry(flat, threshold = 100.0))
    }

    @Test
    fun linearGradientHasLowScore() {
        val width = 64
        val height = 64
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = (x * 255) / (width - 1)
                pixels[y * width + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        val score = BlurDetector.score(pixels, width, height)
        assertTrue("gradient should be nearly flat, got $score", score < 5.0)
    }

    @Test
    fun scoreIsNeverNegative() {
        val score = BlurDetector.score(uniform(8, 8), 8, 8)
        assertTrue(score >= 0.0)
    }
}