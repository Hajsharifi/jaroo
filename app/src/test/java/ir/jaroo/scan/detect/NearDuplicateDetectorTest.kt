package ir.jaroo.scan.detect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NearDuplicateDetectorTest {

    @Test
    fun aChainDoesNotJoinDistantImages() {
        // 0~2 and 2~4 are close, but 0 and 4 are not. Complete linkage must not
        // put all three in one cluster.
        val clusters = NearDuplicateDetector.group(
            mapOf("a" to 0L, "b" to 3L, "c" to 15L),
            maxDistance = 3
        )

        assertEquals(1, clusters.size)
        assertEquals(2, clusters.single().size)
        assertTrue("a" in clusters.single())
        assertTrue("b" in clusters.single())
        assertTrue("c" !in clusters.single())
    }

    @Test
    fun aCompleteTriangleStaysTogether() {
        val clusters = NearDuplicateDetector.group(
            mapOf("a" to 0L, "b" to 3L, "c" to 7L),
            maxDistance = 3
        )

        assertEquals(1, clusters.size)
        assertEquals(3, clusters.single().size)
    }

    @Test
    fun singleImagesAreNotClusters() {
        assertTrue(NearDuplicateDetector.group(mapOf("a" to 0L)).isEmpty())
    }
}
