package ir.jaroo.scan.detect

/** Difference hash (dHash) for images, computed on raw ARGB pixels. */
object PerceptualHash {

    private const val W = 9
    private const val H = 8

    /**
     * Computes a 64-bit difference hash: the image is sampled down to a 9x8
     * luminance grid and each bit records whether a pixel is brighter than its
     * right neighbour.
     */
    fun dHash(pixels: IntArray, width: Int, height: Int): Long {
        require(width > 0 && height > 0) { "width and height must be positive" }
        require(pixels.size >= width * height) { "pixel buffer smaller than width*height" }

        val grid = IntArray(W * H)
        for (gy in 0 until H) {
            val sy = (gy * (height - 1)) / (H - 1).coerceAtLeast(1)
            for (gx in 0 until W) {
                val sx = (gx * (width - 1)) / (W - 1).coerceAtLeast(1)
                grid[gy * W + gx] = luminance(pixels[sy * width + sx])
            }
        }

        var hash = 0L
        var bit = 0
        for (gy in 0 until H) {
            for (gx in 0 until W - 1) {
                val left = grid[gy * W + gx]
                val right = grid[gy * W + gx + 1]
                if (left > right) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    /** Hamming distance between two 64-bit hashes (0..64). */
    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    private fun luminance(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }
}