package ir.jaroo.search

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Perceptual colour search. RGB distance is misleading (green looks much
 * brighter than blue), so colours are compared in CIE Lab.
 */
object ColorSearch {

    fun rank(
        query: Int,
        items: List<Pair<String, List<Int>>>,
        limit: Int = 60,
        maxDistance: Double = 55.0
    ): List<Pair<String, Double>> =
        items.mapNotNull { (path, colors) ->
            val nearest = colors.minOfOrNull { distance(query, it) } ?: return@mapNotNull null
            if (nearest > maxDistance) null else path to nearest
        }
            .sortedBy { it.second }
            .take(limit.coerceAtLeast(1))

    fun distance(a: Int, b: Int): Double {
        val labA = rgbToLab(a)
        val labB = rgbToLab(b)
        return sqrt(
            (labA[0] - labB[0]).pow(2) +
                (labA[1] - labB[1]).pow(2) +
                (labA[2] - labB[2]).pow(2)
        )
    }

    private fun rgbToLab(color: Int): DoubleArray {
        val r = ((color shr 16) and 0xFF) / 255.0
        val g = ((color shr 8) and 0xFF) / 255.0
        val b = (color and 0xFF) / 255.0

        fun pivot(value: Double): Double =
            if (value > 0.04045) ((value + 0.055) / 1.055).pow(2.4) else value / 12.92

        val rl = pivot(r)
        val gl = pivot(g)
        val bl = pivot(b)

        val x = (rl * 0.4124 + gl * 0.3576 + bl * 0.1805) / 0.95047
        val y = (rl * 0.2126 + gl * 0.7152 + bl * 0.0722) / 1.00000
        val z = (rl * 0.0193 + gl * 0.1192 + bl * 0.9505) / 1.08883

        fun f(value: Double): Double =
            if (value > 0.008856) value.pow(1.0 / 3.0) else (7.787 * value) + (16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        return doubleArrayOf(
            116.0 * fy - 16.0,
            500.0 * (fx - fy),
            200.0 * (fy - fz)
        )
    }
}
