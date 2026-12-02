package ir.jaroo.scan.detect

import android.graphics.BitmapFactory

/** Scores a photo's sharpness; behind a seam so the scanner stays testable. */
interface BlurScoreProvider {
    fun score(path: String): Double?
}

/**
 * Decodes a downscaled copy (max 512 px) and runs the Laplacian variance.
 * Downscaling first keeps memory bounded and makes scores comparable.
 */
object AndroidBlurScoreProvider : BlurScoreProvider {

    override fun score(path: String): Double? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 2 || bounds.outHeight <= 2) return null

        var sample = 1
        while (bounds.outWidth / sample > MAX_SIDE || bounds.outHeight / sample > MAX_SIDE) {
            sample *= 2
        }

        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val score = BlurDetector.score(pixels, bitmap.width, bitmap.height)
        bitmap.recycle()
        score
    }.getOrNull()

    private const val MAX_SIDE = 512
}
