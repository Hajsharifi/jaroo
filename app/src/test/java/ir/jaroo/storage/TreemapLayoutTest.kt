package ir.jaroo.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreemapLayoutTest {

    @Test
    fun rectanglesStayInsideTheCanvasAndFillIt() {
        val items = listOf(
            TreemapItem("a", "/a", 50),
            TreemapItem("b", "/b", 30),
            TreemapItem("c", "/c", 20)
        )

        val rects = TreemapLayout.layout(items, 100f, 100f)

        assertEquals(3, rects.size)
        rects.forEach { rect ->
            assertTrue(rect.x >= -0.01f)
            assertTrue(rect.y >= -0.01f)
            assertTrue(rect.x + rect.width <= 100.01f)
            assertTrue(rect.y + rect.height <= 100.01f)
            assertTrue(rect.width >= 0f)
            assertTrue(rect.height >= 0f)
        }
        val area = rects.sumOf { (it.width * it.height).toDouble() }
        assertEquals(10_000.0, area, 2.0)
    }

    @Test
    fun areaIsProportionalToSize() {
        val items = listOf(
            TreemapItem("big", "/big", 75),
            TreemapItem("small", "/small", 25)
        )

        val rects = TreemapLayout.layout(items, 100f, 100f)
        val big = rects.first { it.item.path == "/big" }
        val small = rects.first { it.item.path == "/small" }

        assertEquals(7_500.0, (big.width * big.height).toDouble(), 50.0)
        assertEquals(2_500.0, (small.width * small.height).toDouble(), 50.0)
    }

    @Test
    fun emptyOrZeroSizedInputProducesNothing() {
        assertTrue(TreemapLayout.layout(emptyList(), 100f, 100f).isEmpty())
        assertTrue(
            TreemapLayout.layout(listOf(TreemapItem("zero", "/zero", 0)), 100f, 100f).isEmpty()
        )
    }
}
