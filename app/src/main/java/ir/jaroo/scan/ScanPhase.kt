package ir.jaroo.scan

/**
 * Ordered phases of a scan with the share of the overall percentage each one
 * contributes. Weights must sum to 1 so the bar reaches exactly 100% when the
 * last phase completes.
 */
enum class ScanPhase(val weight: Float) {
    COUNTING(0.05f),
    METADATA(0.40f),
    HASHING(0.25f),
    DUPLICATES(0.10f),
    TAGGING(0.18f),
    FINISHING(0.02f)
}

/** Pure math for turning per-phase work into one honest percentage plus an ETA. */
object ScanProgressCalculator {

    /** Overall 0..100 percentage for a phase and how far that phase has got (0..1). */
    fun overall(phase: ScanPhase, fraction: Float): Float {
        val clamped = fraction.coerceIn(0f, 1f)
        var completed = 0f
        for (candidate in ScanPhase.entries) {
            if (candidate == phase) {
                return ((completed + candidate.weight * clamped) * 100f).coerceIn(0f, 100f)
            }
            completed += candidate.weight
        }
        return 100f
    }

    /** Builds a snapshot for the UI from raw counters. */
    fun at(
        phase: ScanPhase,
        fraction: Float,
        filesSeen: Int,
        totalFiles: Int,
        bytesScanned: Long,
        currentPath: String?,
        etaSeconds: Long? = null,
        paused: Boolean = false
    ) = ScanProgress(
        filesSeen = filesSeen,
        bytesScanned = bytesScanned,
        currentPath = currentPath,
        phase = phase,
        phaseFraction = fraction.coerceIn(0f, 1f),
        totalFiles = totalFiles,
        etaSeconds = etaSeconds,
        paused = paused
    )

    /**
     * Seconds left, or null when the rate is unknown. Rounds up so the UI never
     * shows "0 seconds" while work remains.
     */
    fun etaSeconds(remainingFiles: Int, filesPerSecond: Double): Long? {
        if (remainingFiles <= 0) return 0L
        if (filesPerSecond <= 0.0 || filesPerSecond.isNaN() || filesPerSecond.isInfinite()) return null
        return kotlin.math.ceil(remainingFiles / filesPerSecond).toLong()
    }

    /** Files per second over an elapsed window; 0 when the window is unusable. */
    fun rate(filesProcessed: Int, elapsedMs: Long): Double {
        if (elapsedMs <= 0L || filesProcessed <= 0) return 0.0
        return filesProcessed.toDouble() / (elapsedMs / 1000.0)
    }
}
