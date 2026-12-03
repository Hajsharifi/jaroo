package ir.jaroo.photo

/**
 * Extracts a small palette from raw ARGB pixels. Colours are bucketed at 4 bits
 * per channel, then the most frequent buckets are averaged back to real colours.
 */
object DominantColors {

    fun fromPixels(pixels: IntArray, maxColors: Int = 3): List<Int> {
        if (pixels.isEmpty() || maxColors <= 0) return emptyList()
        val buckets = HashMap<Int, LongArray>()
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val bucket = buckets.getOrPut(key) { LongArray(4) }
            bucket[0]++
            bucket[1] += r
            bucket[2] += g
            bucket[3] += b
        }
        return buckets.entries
            .sortedByDescending { it.value[0] }
            .take(maxColors)
            .map { (_, bucket) ->
                val count = bucket[0].coerceAtLeast(1)
                val r = (bucket[1] / count).toInt().coerceIn(0, 255)
                val g = (bucket[2] / count).toInt().coerceIn(0, 255)
                val b = (bucket[3] / count).toInt().coerceIn(0, 255)
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
    }

    fun toHex(color: Int): String = String.format("#%06X", color and 0xFFFFFF)

    fun parseHex(hex: String): Int? = runCatching {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        (0xFF shl 24) or clean.toInt(16)
    }.getOrNull()

    fun encode(colors: List<Int>): String = colors.joinToString(",") { toHex(it) }

    fun decode(value: String?): List<Int> =
        value?.split(',')?.mapNotNull { parseHex(it) } ?: emptyList()
}
