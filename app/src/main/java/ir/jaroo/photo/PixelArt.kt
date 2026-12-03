package ir.jaroo.photo

import android.graphics.Bitmap

/**
 * Turns a photo into a chunky pixel-art image: downscale, quantise to a small
 * palette, then upscale with nearest-neighbour so the pixels stay square.
 */
object PixelArt {

    fun render(source: Bitmap, targetSize: Int, paletteSize: Int): Bitmap {
        val size = targetSize.coerceIn(8, 128)
        val paletteCount = paletteSize.coerceIn(2, 64)
        val small = Bitmap.createScaledBitmap(source, size, size, true)
        val pixels = IntArray(size * size)
        small.getPixels(pixels, 0, size, 0, 0, size, size)
        if (small !== source) small.recycle()

        val palette = buildPalette(pixels, paletteCount)
        val mapped = IntArray(pixels.size) { index ->
            nearest(pixels[index], palette)
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        out.setPixels(mapped, 0, size, 0, 0, size, size)
        val scaled = Bitmap.createScaledBitmap(out, size * 8, size * 8, false)
        if (scaled !== out) out.recycle()
        return scaled
    }

    private fun buildPalette(pixels: IntArray, count: Int): IntArray {
        val buckets = HashMap<Int, Int>()
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
            buckets[key] = (buckets[key] ?: 0) + 1
        }
        val palette = buckets.entries
            .sortedByDescending { it.value }
            .take(count)
            .map { (key, _) ->
                val r = ((key shr 6) and 0x7) * 36
                val g = ((key shr 3) and 0x7) * 36
                val b = (key and 0x7) * 36
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            .toIntArray()
        return if (palette.isEmpty()) intArrayOf(0xFF000000.toInt()) else palette
    }

    private fun nearest(color: Int, palette: IntArray): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        var best = palette[0]
        var bestDistance = Int.MAX_VALUE
        for (candidate in palette) {
            val cr = (candidate shr 16) and 0xFF
            val cg = (candidate shr 8) and 0xFF
            val cb = candidate and 0xFF
            val distance = (r - cr) * (r - cr) + (g - cg) * (g - cg) + (b - cb) * (b - cb)
            if (distance < bestDistance) {
                bestDistance = distance
                best = candidate
            }
        }
        return best
    }
}
