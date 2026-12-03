package ir.jaroo.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroShotTaggerTest {

    @Test
    fun ranksTheClosestLabelFirst() {
        val image = floatArrayOf(1f, 0f)
        val labels = mapOf(
            "ساحل" to floatArrayOf(1f, 0f),
            "غذا" to floatArrayOf(0f, 1f)
        )

        val tags = ZeroShotTagger.rank(image, labels, threshold = 0.5f)

        assertEquals(listOf("ساحل"), tags.map { it.tag })
    }

    @Test
    fun thresholdDropsWeakMatches() {
        val image = floatArrayOf(1f, 0f)
        val labels = mapOf("ضعیف" to floatArrayOf(0.2f, 0.98f))
        assertTrue(ZeroShotTagger.rank(image, labels, threshold = 0.5f).isEmpty())
    }

    @Test
    fun maxTagsCapsTheResult() {
        val image = floatArrayOf(1f, 0f)
        val labels = (1..10).associate { "t$it" to floatArrayOf(1f, 0f) }
        assertEquals(3, ZeroShotTagger.rank(image, labels, maxTags = 3).size)
    }
}
