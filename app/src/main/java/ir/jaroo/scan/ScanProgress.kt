package ir.jaroo.scan

/**
 * Snapshot of scan progress delivered to the UI.
 *
 * The first three fields keep the original positional signature so existing
 * call sites keep compiling; everything else carries the honest percentage.
 */
data class ScanProgress(
    val filesSeen: Int,
    val bytesScanned: Long,
    val currentPath: String? = null,
    val phase: ScanPhase = ScanPhase.COUNTING,
    val phaseFraction: Float = 0f,
    val totalFiles: Int = 0,
    val etaSeconds: Long? = null,
    val paused: Boolean = false
) {
    /** Weighted 0..100 completion of the whole scan. */
    val overallPercent: Float
        get() = ScanProgressCalculator.overall(phase, phaseFraction)
}

/** Outcome of a scan run. Partial results are persisted even when cancelled. */
data class ScanResult(
    val completed: Boolean,
    val cancelled: Boolean,
    val filesSeen: Int,
    val bytesScanned: Long,
    val errors: Int
)
