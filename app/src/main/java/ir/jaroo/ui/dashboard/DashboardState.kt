package ir.jaroo.ui.dashboard

import ir.jaroo.scan.metadata.StorageSummary
import ir.jaroo.scan.ScanProgress
import ir.jaroo.storage.StorageForecast

/** One recommendation category as shown on the dashboard. */
data class CategorySummary(
    val tag: String,
    val title: String,
    val count: Int,
    val totalBytes: Long,
    val isWarning: Boolean = false,
    val aiHint: String? = null
)

/**
 * Everything the dashboard renders.
 *
 * "freed" only counts space actually reclaimed (purged from trash);
 * "trashBytes" is pending and still occupying storage.
 */
data class DashboardState(
    val totalBytes: Long = 0,
    val freeBytes: Long = 0,
    val usedBytes: Long = 0,
    val freedBytes: Long = 0,
    val trashBytes: Long = 0,
    val categories: List<CategorySummary> = emptyList(),
    val hasCompletedScan: Boolean = false,
    val scanning: Boolean = false,
    val progress: ScanProgress? = null,
    val trend: List<TrendPoint> = emptyList(),
    val forecast: StorageForecast = StorageForecast(0, null)
)

/** Builds dashboard state from raw inputs. Pure so it is easy to test. */
object DashboardStateBuilder {

    fun build(
        storage: StorageSummary,
        freedBytes: Long,
        trashBytes: Long,
        categories: List<CategorySummary>,
        hasCompletedScan: Boolean,
        scanning: Boolean
    ) = DashboardState(
        totalBytes = storage.totalBytes,
        freeBytes = storage.freeBytes,
        usedBytes = storage.usedBytes,
        freedBytes = freedBytes,
        trashBytes = trashBytes,
        categories = categories,
        hasCompletedScan = hasCompletedScan,
        scanning = scanning
    )
}