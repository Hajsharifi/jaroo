package ir.jaroo.photo

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OcrImagePreprocessorTest {

    private fun bitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        for (y in 0 until 100) {
            for (x in 0 until 100) {
                bitmap.setPixel(x, y, if (x < 50) Color.RED else Color.BLUE)
            }
        }
        return bitmap
    }

    @Test
    fun preprocessKeepsSizeAndMakesItGray() {
        val source = bitmap()
        val processed = OcrImagePreprocessor.preprocess(source)

        assertEquals(100, processed.width)
        assertEquals(100, processed.height)
        val pixel = processed.getPixel(10, 10)
        assertEquals(Color.red(pixel), Color.green(pixel))
        assertEquals(Color.green(pixel), Color.blue(pixel))
    }

    @Test
    fun tilesSplitIntoFourOverlappingParts() {
        val source = bitmap()
        val tiles = OcrImagePreprocessor.tiles(source, rows = 2, cols = 2)

        assertEquals(4, tiles.size)
        tiles.forEach {
            assertTrue(it.width > 0)
            assertTrue(it.height > 0)
        }
    }

    @Test
    fun jpegIsNotEmpty() {
        assertTrue(OcrImagePreprocessor.toJpeg(bitmap()).isNotEmpty())
    }
}
