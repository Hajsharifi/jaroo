package ir.jaroo.scan

import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Remembers the last scan snapshot so the dashboard can show "scan paused at
 * 43%" after the process is killed, and resume from the same session.
 */
interface ScanProgressStore {
    suspend fun save(progress: ScanProgress)
    suspend fun load(): ScanProgress?
    suspend fun clear()
}

/** DataStore-backed implementation used by the app. */
class DataStoreScanProgressStore(
    private val settings: SettingsRepository
) : ScanProgressStore {

    override suspend fun save(progress: ScanProgress) {
        settings.saveScanProgress(progress)
    }

    override suspend fun load(): ScanProgress? = settings.savedScanProgress.first()

    override suspend fun clear() {
        settings.clearScanProgress()
    }
}
