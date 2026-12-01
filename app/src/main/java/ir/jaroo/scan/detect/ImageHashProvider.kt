package ir.jaroo.scan.detect

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Reads just enough pixels to fingerprint a photo. Kept behind an interface so
 * the scan can be unit-tested on the JVM without Android graphics.
 */
interface ImageHashProvider {
    fun perceptualHash(path: String): Long?
}

/** Decodes a downscaled copy and computes a dHash; never throws. */
object AndroidImageHashProvider : ImageHashProvider {

    override fun perceptualHash(path: String): Long? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        val minSide = minOf(bounds.outWidth, bounds.outHeight)
        while (minSide / (sample * 2) >= 32) sample *= 2

        val bitmap: Bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return null

        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            PerceptualHash.dHash(pixels, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()
}
