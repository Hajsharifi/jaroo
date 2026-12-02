package ir.jaroo.ui.dashboard

import ir.jaroo.data.db.entity.ScanSession

data class TrendPoint(
    val startedAt: Long,
    val bytes: Long
)

/**
 * The last few completed scans, oldest first, for the dashboard trend.
 *
 * `bytesScanned` is the sum of the files seen in that scan, so the chart is
 * labelled "حجم اسکن‌شده" rather than claiming to be exact disk usage.
 */
object StorageTrend {

    fun build(sessions: List<ScanSession>, limit: Int = 10): List<TrendPoint> =
        sessions
            .filter { it.isCompleted }
            .sortedBy { it.startedAt }
            .takeLast(limit)
            .map { TrendPoint(it.startedAt, it.bytesScanned) }
}
