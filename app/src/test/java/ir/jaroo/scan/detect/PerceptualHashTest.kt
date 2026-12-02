package ir.jaroo.scan.detect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerceptualHashTest {

    private fun uniform(width: Int, height: Int, argb: Int) = IntArray(width * height) { argb }

    private fun horizontalGradient(width: Int, height: Int): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = (x * 255) / (width - 1).coerceAtLeast(1)
                pixels[y * width + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return pixels
    }

    private fun horizontalGradientReversed(width: Int, height: Int): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = 255 - (x * 255) / (width - 1).coerceAtLeast(1)
                pixels[y * width + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return pixels
    }

    @Test
    fun identicalImagesHaveZeroDistance() {
        val pixels = horizontalGradient(90, 80)
        val a = PerceptualHash.dHash(pixels, 90, 80)
        val b = PerceptualHash.dHash(pixels, 90, 80)
        assertEquals(0, PerceptualHash.distance(a, b))
    }

    @Test
    fun uniformImageHasStableHash() {
        val pixels = uniform(90, 80, 0xFF808080.toInt())
        val a = PerceptualHash.dHash(pixels, 90, 80)
        val b = PerceptualHash.dHash(pixels, 90, 80)
        assertEquals(a, b)
        assertEquals(0, PerceptualHash.distance(a, b))
    }

    @Test
    fun differentGradientsAreFarApart() {
        val a = PerceptualHash.dHash(horizontalGradient(90, 80), 90, 80)
        val b = PerceptualHash.dHash(horizontalGradientReversed(90, 80), 90, 80)
        assertTrue(PerceptualHash.distance(a, b) > 5)
    }

    @Test
    fun distanceIsSymmetricAndBounded() {
        val a = 0x0F0F0F0F0F0F0F0FL
        val b = 0x1234567890ABCDEFL
        assertEquals(PerceptualHash.distance(a, b), PerceptualHash.distance(b, a))
        assertTrue(PerceptualHash.distance(a, b) in 0..64)
    }

    @Test
    fun nearDuplicateGroupingDoesNotChainDistantImages() {
        // 1~2 and 2~3, but 1 is far from 3. Complete linkage keeps 3 out.
        val h1 = 0L
        val h2 = 0b11L            // distance 2 from h1
        val h3 = 0b1111L          // distance 2 from h2, 4 from h1
        val groups = NearDuplicateDetector.group(
            mapOf("a" to h1, "b" to h2, "c" to h3),
            maxDistance = 2
        )
        assertEquals(1, groups.size)
        assertEquals(setOf("a", "b"), groups[0].toSet())
    }

    @Test
    fun singleMemberClustersOmitted() {
        val groups = NearDuplicateDetector.group(mapOf("a" to 0L), maxDistance = 5)
        assertTrue(groups.isEmpty())
    }

    @Test
    fun distantHashesNotGrouped() {
        val groups = NearDuplicateDetector.group(
            mapOf("a" to 0L, "b" to 0xFFFFFFFFFFFFFFFFuL.toLong()),
            maxDistance = 5
        )
        assertTrue(groups.isEmpty())
    }
}