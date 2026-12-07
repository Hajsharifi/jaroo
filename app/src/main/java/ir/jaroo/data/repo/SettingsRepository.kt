package ir.jaroo.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import ir.jaroo.data.prefs.SettingsDefaults
import ir.jaroo.data.prefs.SettingsKeys
import ir.jaroo.data.prefs.jarooSettings
import ir.jaroo.scan.ScanPhase
import ir.jaroo.scan.ScanProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepository constructor(
    private val context: Context
) {
    private val data = context.jarooSettings.data

    val minFileSize: Flow<Long> =
        data.map { it[SettingsKeys.MIN_FILE_SIZE] ?: SettingsDefaults.MIN_FILE_SIZE }

    val screenshotMaxAgeDays: Flow<Int> =
        data.map { it[SettingsKeys.SCREENSHOT_MAX_AGE_DAYS] ?: SettingsDefaults.SCREENSHOT_MAX_AGE_DAYS }

    val downloadMaxAgeDays: Flow<Int> =
        data.map { it[SettingsKeys.DOWNLOAD_MAX_AGE_DAYS] ?: SettingsDefaults.DOWNLOAD_MAX_AGE_DAYS }

    val archiveMaxAgeDays: Flow<Int> =
        data.map { it[SettingsKeys.ARCHIVE_MAX_AGE_DAYS] ?: SettingsDefaults.ARCHIVE_MAX_AGE_DAYS }

    val largeFileThreshold: Flow<Long> =
        data.map { it[SettingsKeys.LARGE_FILE_THRESHOLD] ?: SettingsDefaults.LARGE_FILE_THRESHOLD }

    val blurThreshold: Flow<Float> =
        data.map { it[SettingsKeys.BLUR_THRESHOLD] ?: SettingsDefaults.BLUR_THRESHOLD }

    val includeHiddenFiles: Flow<Boolean> =
        data.map { it[SettingsKeys.INCLUDE_HIDDEN_FILES] ?: SettingsDefaults.INCLUDE_HIDDEN_FILES }

    val excludedPaths: Flow<Set<String>> =
        data.map { it[SettingsKeys.EXCLUDED_PATHS] ?: emptySet() }

    val activeModelId: Flow<String> =
        data.map { it[SettingsKeys.ACTIVE_MODEL_ID] ?: "" }

    val modelDownloadUrl: Flow<String> =
        data.map { it[SettingsKeys.MODEL_DOWNLOAD_URL] ?: "" }

    val modelChecksum: Flow<String> =
        data.map { it[SettingsKeys.MODEL_CHECKSUM] ?: "" }

    val autoPurgeDays: Flow<Int> =
        data.map { it[SettingsKeys.AUTO_PURGE_DAYS] ?: SettingsDefaults.AUTO_PURGE_DAYS }

    val autoPurgeEnabled: Flow<Boolean> =
        data.map { it[SettingsKeys.AUTO_PURGE_ENABLED] ?: SettingsDefaults.AUTO_PURGE_ENABLED }

    val themeMode: Flow<Int> =
        data.map { it[SettingsKeys.THEME_MODE] ?: SettingsDefaults.THEME_MODE }

    val pinnedPaths: Flow<Set<String>> =
        data.map { it[SettingsKeys.PINNED_PATHS] ?: emptySet() }

    val searchHistory: Flow<List<String>> =
        data.map { prefs ->
            prefs[SettingsKeys.SEARCH_HISTORY]
                ?.split('\n')
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        }

    val savedSearches: Flow<List<String>> =
        data.map { prefs ->
            prefs[SettingsKeys.SAVED_SEARCHES]
                ?.split('\n')
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        }

    val indexDimension: Flow<Int> =
        data.map { it[SettingsKeys.INDEX_DIMENSION] ?: SettingsDefaults.INDEX_DIMENSION }

    val scanReminderEnabled: Flow<Boolean> =
        data.map {
            it[SettingsKeys.SCAN_REMINDER_ENABLED] ?: SettingsDefaults.SCAN_REMINDER_ENABLED
        }

    val scanReminderDays: Flow<Int> =
        data.map { it[SettingsKeys.SCAN_REMINDER_DAYS] ?: SettingsDefaults.SCAN_REMINDER_DAYS }

    val periodicScanEnabled: Flow<Boolean> =
        data.map {
            it[SettingsKeys.PERIODIC_SCAN_ENABLED] ?: SettingsDefaults.PERIODIC_SCAN_ENABLED
        }

    val appPinEnabled: Flow<Boolean> =
        data.map {
            it[SettingsKeys.APP_PIN_ENABLED] ?: SettingsDefaults.APP_PIN_ENABLED
        }

    /** Stored as a salted hash; never the raw PIN. */
    val appPinHash: Flow<String> =
        data.map { it[SettingsKeys.APP_PIN_HASH] ?: "" }

    suspend fun setAppPin(pin: String) {
        context.jarooSettings.edit {
            it[SettingsKeys.APP_PIN_HASH] = hashPin(pin)
            it[SettingsKeys.APP_PIN_ENABLED] = true
        }
    }

    suspend fun clearAppPin() {
        context.jarooSettings.edit {
            it.remove(SettingsKeys.APP_PIN_HASH)
            it[SettingsKeys.APP_PIN_ENABLED] = false
        }
    }

    /** Verifies [pin] against the stored hash. */
    suspend fun verifyAppPin(pin: String): Boolean {
        val stored = appPinHash.first()
        if (stored.isBlank()) return false
        return hashPin(pin) == stored
    }

    private fun hashPin(pin: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        // A fixed, app-specific salt: the goal is to avoid plain-text PINs at rest,
        // not to resist offline attack on a stolen device.
        val salted = "jaroo:$pin:pin".toByteArray(Charsets.UTF_8)
        return digest.digest(salted).joinToString("") { "%02x".format(it) }
    }

    val trashReminderEnabled: Flow<Boolean> =
        data.map {
            it[SettingsKeys.TRASH_REMINDER_ENABLED] ?: SettingsDefaults.TRASH_REMINDER_ENABLED
        }

    val trashReminderLastAt: Flow<Long> =
        data.map {
            it[SettingsKeys.TRASH_REMINDER_LAST_AT] ?: SettingsDefaults.TRASH_REMINDER_LAST_AT
        }

    val firstRunComplete: Flow<Boolean> =
        data.map { it[SettingsKeys.FIRST_RUN_COMPLETE] ?: SettingsDefaults.FIRST_RUN_COMPLETE }

    val allFilesAccessGranted: Flow<Boolean> =
        data.map { it[SettingsKeys.ALL_FILES_ACCESS_GRANTED] ?: SettingsDefaults.ALL_FILES_ACCESS_GRANTED }

    suspend fun setMinFileSize(value: Long) {
        context.jarooSettings.edit { it[SettingsKeys.MIN_FILE_SIZE] = value }
    }

    suspend fun setScreenshotMaxAgeDays(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.SCREENSHOT_MAX_AGE_DAYS] = value }
    }

    suspend fun setDownloadMaxAgeDays(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.DOWNLOAD_MAX_AGE_DAYS] = value }
    }

    suspend fun setArchiveMaxAgeDays(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.ARCHIVE_MAX_AGE_DAYS] = value }
    }

    suspend fun setLargeFileThreshold(value: Long) {
        context.jarooSettings.edit { it[SettingsKeys.LARGE_FILE_THRESHOLD] = value }
    }

    suspend fun setBlurThreshold(value: Float) {
        context.jarooSettings.edit { it[SettingsKeys.BLUR_THRESHOLD] = value }
    }

    suspend fun setIncludeHiddenFiles(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.INCLUDE_HIDDEN_FILES] = value }
    }

    suspend fun setExcludedPaths(paths: Set<String>) {
        context.jarooSettings.edit { it[SettingsKeys.EXCLUDED_PATHS] = paths }
    }

    suspend fun addExcludedPath(path: String) {
        context.jarooSettings.edit { prefs ->
            prefs[SettingsKeys.EXCLUDED_PATHS] = (prefs[SettingsKeys.EXCLUDED_PATHS] ?: emptySet()) + path
        }
    }

    suspend fun removeExcludedPath(path: String) {
        context.jarooSettings.edit { prefs ->
            prefs[SettingsKeys.EXCLUDED_PATHS] = (prefs[SettingsKeys.EXCLUDED_PATHS] ?: emptySet()) - path
        }
    }

    suspend fun setActiveModelId(value: String) {
        context.jarooSettings.edit { it[SettingsKeys.ACTIVE_MODEL_ID] = value }
    }

    suspend fun setModelDownloadUrl(value: String) {
        context.jarooSettings.edit { it[SettingsKeys.MODEL_DOWNLOAD_URL] = value }
    }

    suspend fun setModelChecksum(value: String) {
        context.jarooSettings.edit { it[SettingsKeys.MODEL_CHECKSUM] = value }
    }

    suspend fun setAutoPurgeDays(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.AUTO_PURGE_DAYS] = value }
    }

    suspend fun setAutoPurgeEnabled(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.AUTO_PURGE_ENABLED] = value }
    }

    suspend fun setThemeMode(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.THEME_MODE] = value }
    }

    suspend fun setPinnedPaths(paths: Set<String>) {
        context.jarooSettings.edit { it[SettingsKeys.PINNED_PATHS] = paths }
    }

    suspend fun togglePinnedPath(path: String): Boolean {
        var pinned = false
        context.jarooSettings.edit { prefs ->
            val current = prefs[SettingsKeys.PINNED_PATHS] ?: emptySet()
            pinned = path !in current
            prefs[SettingsKeys.PINNED_PATHS] = if (pinned) current + path else current - path
        }
        return pinned
    }

    suspend fun setSearchHistory(queries: List<String>) {
        context.jarooSettings.edit {
            it[SettingsKeys.SEARCH_HISTORY] = queries.joinToString("\n")
        }
    }

    suspend fun setSavedSearches(queries: List<String>) {
        context.jarooSettings.edit {
            it[SettingsKeys.SAVED_SEARCHES] = queries.joinToString("\n")
        }
    }

    suspend fun setIndexDimension(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.INDEX_DIMENSION] = value }
    }

    suspend fun setScanReminderEnabled(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.SCAN_REMINDER_ENABLED] = value }
    }

    suspend fun setScanReminderDays(value: Int) {
        context.jarooSettings.edit { it[SettingsKeys.SCAN_REMINDER_DAYS] = value }
    }

    suspend fun setTrashReminderEnabled(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.TRASH_REMINDER_ENABLED] = value }
    }

    suspend fun setPeriodicScanEnabled(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.PERIODIC_SCAN_ENABLED] = value }
    }

    suspend fun setTrashReminderLastAt(value: Long) {
        context.jarooSettings.edit { it[SettingsKeys.TRASH_REMINDER_LAST_AT] = value }
    }

    suspend fun setFirstRunComplete(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.FIRST_RUN_COMPLETE] = value }
    }

    suspend fun setAllFilesAccessGranted(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.ALL_FILES_ACCESS_GRANTED] = value }
    }

    /** Last scan snapshot, or null when there is nothing to resume. */
    val savedScanProgress: Flow<ScanProgress?> = data.map { prefs ->
        val phase = prefs[SettingsKeys.SCAN_PHASE]
            ?.let { name -> runCatching { ScanPhase.valueOf(name) }.getOrNull() }
            ?: return@map null
        ScanProgress(
            filesSeen = prefs[SettingsKeys.SCAN_FILES_SEEN] ?: 0,
            bytesScanned = prefs[SettingsKeys.SCAN_BYTES] ?: 0L,
            currentPath = prefs[SettingsKeys.SCAN_CURRENT_PATH],
            phase = phase,
            phaseFraction = prefs[SettingsKeys.SCAN_PHASE_FRACTION] ?: 0f,
            totalFiles = prefs[SettingsKeys.SCAN_TOTAL_FILES] ?: 0,
            paused = prefs[SettingsKeys.SCAN_PAUSED] ?: false
        )
    }

    suspend fun saveScanProgress(progress: ScanProgress) {
        context.jarooSettings.edit { prefs ->
            prefs[SettingsKeys.SCAN_PHASE] = progress.phase.name
            prefs[SettingsKeys.SCAN_PHASE_FRACTION] = progress.phaseFraction
            prefs[SettingsKeys.SCAN_FILES_SEEN] = progress.filesSeen
            prefs[SettingsKeys.SCAN_TOTAL_FILES] = progress.totalFiles
            prefs[SettingsKeys.SCAN_BYTES] = progress.bytesScanned
            prefs[SettingsKeys.SCAN_CURRENT_PATH] = progress.currentPath ?: ""
            prefs[SettingsKeys.SCAN_PAUSED] = progress.paused
            prefs[SettingsKeys.SCAN_SAVED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearScanProgress() {
        context.jarooSettings.edit { prefs ->
            prefs.remove(SettingsKeys.SCAN_PHASE)
            prefs.remove(SettingsKeys.SCAN_PHASE_FRACTION)
            prefs.remove(SettingsKeys.SCAN_FILES_SEEN)
            prefs.remove(SettingsKeys.SCAN_TOTAL_FILES)
            prefs.remove(SettingsKeys.SCAN_BYTES)
            prefs.remove(SettingsKeys.SCAN_CURRENT_PATH)
            prefs.remove(SettingsKeys.SCAN_PAUSED)
            prefs.remove(SettingsKeys.SCAN_SAVED_AT)
        }
    }
}
