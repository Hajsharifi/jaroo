package ir.jaroo.scan.detect

/**
 * Blur detection using the variance of the Laplacian.
 *
 * A sharp image has strong second derivatives (high variance); a blurred or
 * flat image has low variance. Scores are only comparable for images of the
 * same scale, so callers should downscale photos to a fixed size first.
 */
object BlurDetector {

    /** Variance of the Laplacian over the luminance channel. */
    fun score(pixels: IntArray, width: Int, height: Int): Double {
        require(width > 2 && height > 2) { "image must be at least 3x3" }
        require(pixels.size >= width * height) { "pixel buffer smaller than width*height" }

        val lum = IntArray(width * height) { i ->
            val argb = pixels[i]
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            (r * 299 + g * 587 + b * 114) / 1000
        }

        var sum = 0.0
        var sumSq = 0.0
        var count = 0

        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val center = lum[y * width + x]
                val laplacian = (
                    lum[(y - 1) * width + x] +
                        lum[(y + 1) * width + x] +
                        lum[y * width + (x - 1)] +
                        lum[y * width + (x + 1)] -
                        4 * center
                    ).toDouble()

                sum += laplacian
                sumSq += laplacian * laplacian
                count++
            }
        }

        if (count == 0) return 0.0
        val mean = sum / count
        return (sumSq / count) - (mean * mean)
    }

    /** True when [score] is below [threshold]. Threshold is device-tuned. */
    fun isBlurry(score: Double, threshold: Double): Boolean = score < threshold
}