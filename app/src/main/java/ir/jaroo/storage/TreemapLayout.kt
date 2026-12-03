package ir.jaroo.storage

/** One folder or file shown on the storage map. */
data class TreemapItem(
    val label: String,
    val path: String,
    val sizeBytes: Long
)

/** A laid-out rectangle in the same coordinate space as the requested canvas. */
data class TreemapRect(
    val item: TreemapItem,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

/**
 * Squarified treemap layout. Pure geometry, so the "areas are proportional and
 * rectangles do not overlap" rules can be tested without Android.
 */
object TreemapLayout {

    fun layout(items: List<TreemapItem>, width: Float, height: Float): List<TreemapRect> {
        val positive = items.filter { it.sizeBytes > 0 }
            .sortedByDescending { it.sizeBytes }
        if (positive.isEmpty() || width <= 0f || height <= 0f) return emptyList()

        val out = mutableListOf<TreemapRect>()
        squarify(positive, 0.0, 0.0, width.toDouble(), height.toDouble(), out)
        return out
    }

    private fun squarify(
        items: List<TreemapItem>,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        out: MutableList<TreemapRect>
    ) {
        if (items.isEmpty() || w <= 0.0 || h <= 0.0) return
        if (items.size == 1) {
            out += rect(items[0], x, y, w, h)
            return
        }

        val total = items.sumOf { it.sizeBytes }.toDouble()
        val vertical = w >= h
        val side = if (vertical) h else w

        val row = mutableListOf<TreemapItem>()
        val rowAreas = mutableListOf<Double>()
        var rowArea = 0.0
        var bestAspect = Double.MAX_VALUE
        var index = 0

        while (index < items.size) {
            val item = items[index]
            val area = item.sizeBytes / total * w * h
            val candidateAreas = rowAreas + area
            val candidateArea = rowArea + area
            val aspect = worstAspect(candidateAreas, candidateArea, side)
            if (row.isEmpty() || aspect <= bestAspect) {
                row += item
                rowAreas += area
                rowArea = candidateArea
                bestAspect = aspect
                index++
            } else {
                break
            }
        }

        val thickness = if (side <= 0.0) 0.0 else rowArea / side
        var offset = 0.0
        row.forEachIndexed { i, item ->
            val length = if (thickness <= 0.0) 0.0 else rowAreas[i] / thickness
            if (vertical) {
                out += rect(item, x, y + offset, thickness, length)
            } else {
                out += rect(item, x + offset, y, length, thickness)
            }
            offset += length
        }

        val remaining = items.drop(row.size)
        if (remaining.isEmpty()) return
        if (vertical) {
            squarify(remaining, x + thickness, y, w - thickness, h, out)
        } else {
            squarify(remaining, x, y + thickness, w, h - thickness, out)
        }
    }

    private fun worstAspect(areas: List<Double>, totalArea: Double, side: Double): Double {
        if (areas.isEmpty() || totalArea <= 0.0 || side <= 0.0) return Double.MAX_VALUE
        val max = areas.maxOrNull() ?: return Double.MAX_VALUE
        val min = areas.minOrNull() ?: return Double.MAX_VALUE
        if (min <= 0.0) return Double.MAX_VALUE
        val side2 = side * side
        val area2 = totalArea * totalArea
        return maxOf(side2 * max / area2, area2 / (side2 * min))
    }

    private fun rect(item: TreemapItem, x: Double, y: Double, w: Double, h: Double) =
        TreemapRect(
            item = item,
            x = x.toFloat(),
            y = y.toFloat(),
            width = w.toFloat().coerceAtLeast(0f),
            height = h.toFloat().coerceAtLeast(0f)
        )
}
