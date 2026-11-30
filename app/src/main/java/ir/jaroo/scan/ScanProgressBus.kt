package ir.jaroo.scan

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide channel between the scan service and every UI that wants live
 * progress. A StateFlow keeps the latest snapshot, so a screen that opens
 * mid-scan renders the current percentage immediately.
 */
object ScanProgressBus {

    private val _progress = MutableStateFlow<ScanProgress?>(null)
    val progress: StateFlow<ScanProgress?> = _progress.asStateFlow()

    fun publish(progress: ScanProgress) {
        _progress.value = progress
    }

    fun reset() {
        _progress.value = null
    }
}
