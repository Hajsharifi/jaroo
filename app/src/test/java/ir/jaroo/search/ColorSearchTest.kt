package ir.jaroo.search

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorSearchTest {

    @Test
    fun redQueryRanksRedFirst() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val green = 0xFF00FF00.toInt()

        val ranked = ColorSearch.rank(
            query = red,
            items = listOf(
                "/blue" to listOf(blue),
                "/red" to listOf(red),
                "/green" to listOf(green)
            )
        )

        assertEquals("/red", ranked.first().first)
    }

    @Test
    fun farColoursAreDropped() {
        val ranked = ColorSearch.rank(
            query = 0xFFFF0000.toInt(),
            items = listOf("/blue" to listOf(0xFF0000FF.toInt())),
            maxDistance = 10.0
        )
        assertEquals(0, ranked.size)
    }

    @Test
    fun identicalColoursHaveZeroDistance() {
        val color = 0xFF336699.toInt()
        assertEquals(0.0, ColorSearch.distance(color, color), 0.001)
    }
}
