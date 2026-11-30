package ir.jaroo.scan

/** Snapshot of scan progress delivered to the UI. */
data class ScanProgress(
    val filesSeen: Int,
    val bytesScanned: Long,
    val currentPath: String? = null
)

/** Outcome of a scan run. Partial results are persisted even when cancelled. */
data class ScanResult(
    val completed: Boolean,
    val cancelled: Boolean,
    val filesSeen: Int,
    val bytesScanned: Long,
    val errors: Int
)