package ir.jaroo.storage

/** A simple linear projection of storage use. */
data class StorageForecast(
    val dailyGrowthBytes: Long,
    val daysUntilFull: Int?
)

/**
 * Fits a line through the last scan totals. It is deliberately simple: a
 * personal phone's storage use is noisy, and a confident-looking model would
 * be worse than a rough "about N days" hint.
 */
object StorageForecastCalculator {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun forecast(
        points: List<Pair<Long, Long>>,
        totalBytes: Long,
        nowMs: Long
    ): StorageForecast {
        if (points.size < 2 || totalBytes <= 0L) return StorageForecast(0, null)
        val sorted = points.sortedBy { it.first }
        val first = sorted.first().first
        val xs = sorted.map { (it.first - first) / DAY_MS.toDouble() }
        val ys = sorted.map { it.second.toDouble() }
        val meanX = xs.average()
        val meanY = ys.average()
        val denominator = xs.sumOf { (it - meanX) * (it - meanX) }
        if (denominator <= 0.0) return StorageForecast(0, null)

        val slope = xs.zip(ys).sumOf { (x, y) -> (x - meanX) * (y - meanY) } / denominator
        val intercept = meanY - slope * meanX
        val nowX = (nowMs - first) / DAY_MS.toDouble()
        val predictedNow = intercept + slope * nowX
        val remaining = totalBytes - predictedNow
        val days = when {
            slope <= 0.0 -> null
            remaining <= 0.0 -> 0
            else -> (remaining / slope).toInt().coerceAtLeast(0)
        }
        return StorageForecast(dailyGrowthBytes = slope.toLong(), daysUntilFull = days)
    }
}
