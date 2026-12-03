package ir.jaroo.photo

import kotlin.math.roundToInt

/**
 * A 0..100 quality hint for a photo. It is intentionally cheap: the scan
 * already stores blur and dimensions, so no extra image read is needed.
 */
object PhotoQuality {

    fun score(blurScore: Double?, width: Int?, height: Int?, sizeBytes: Long): Int {
        val sharpness = ((blurScore ?: 0.0) / 200.0).coerceIn(0.0, 1.0)
        val pixels = ((width ?: 0).toLong() * (height ?: 0)).coerceAtLeast(0L)
        val resolution = (pixels / 12_000_000.0).coerceIn(0.0, 1.0)
        val size = (sizeBytes / 4_000_000.0).coerceIn(0.0, 1.0)
        return (sharpness * 50.0 + resolution * 30.0 + size * 20.0)
            .roundToInt()
            .coerceIn(0, 100)
    }
}
