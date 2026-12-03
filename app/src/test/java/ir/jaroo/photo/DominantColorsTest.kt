package ir.jaroo.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DominantColorsTest {

    @Test
    fun solidRedImageProducesRed() {
        val pixels = IntArray(100) { 0xFFFF0000.toInt() }
        val colors = DominantColors.fromPixels(pixels, maxColors = 3)

        assertEquals(1, colors.size)
        val red = (colors[0] shr 16) and 0xFF
        val green = (colors[0] shr 8) and 0xFF
        val blue = colors[0] and 0xFF
        assertTrue(red > 240)
        assertTrue(green < 15)
        assertTrue(blue < 15)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val pixels = intArrayOf(0x00FF0000, 0xFF0000FF.toInt())
        val colors = DominantColors.fromPixels(pixels)
        assertEquals(1, colors.size)
        assertEquals(0xFF, (colors[0] ushr 24) and 0xFF)
    }

    @Test
    fun hexRoundTrip() {
        val color = 0xFF12AB34.toInt()
        val hex = DominantColors.toHex(color)
        assertEquals(color, DominantColors.parseHex(hex))
        assertEquals(listOf(color), DominantColors.decode(DominantColors.encode(listOf(color))))
    }
}
