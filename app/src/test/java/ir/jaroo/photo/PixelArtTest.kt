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
class PixelArtTest {

    @Test
    fun outputIsUpscaledAndUsesASmallPalette() {
        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                source.setPixel(x, y, if (x < 32) Color.RED else Color.BLUE)
            }
        }

        val art = PixelArt.render(source, targetSize = 16, paletteSize = 4)

        assertEquals(128, art.width)
        assertEquals(128, art.height)
        val colors = mutableSetOf<Int>()
        for (y in 0 until art.height step 8) {
            for (x in 0 until art.width step 8) {
                colors += art.getPixel(x, y)
            }
        }
        assertTrue("palette should stay small, was ${colors.size}", colors.size <= 4)
    }
}
