package ir.jaroo.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageUtilTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun downscaleFileCapsTheLongestSide() {
        val bitmap = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
        val file = File(tmp.root, "big.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()

        val bytes = ImageUtil.downscaleFile(file.absolutePath, maxSide = 512)
        assertNotNull(bytes)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes!!.size, bounds)
        assertTrue(bounds.outWidth <= 512)
        assertTrue(bounds.outHeight <= 512)
    }
}
