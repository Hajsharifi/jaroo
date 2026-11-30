package ir.jaroo.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import ir.jaroo.data.prefs.SettingsDefaults
import ir.jaroo.data.prefs.SettingsKeys
import ir.jaroo.data.prefs.jarooSettings
import kotlinx.coroutines.flow.Flow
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

    suspend fun setFirstRunComplete(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.FIRST_RUN_COMPLETE] = value }
    }

    suspend fun setAllFilesAccessGranted(value: Boolean) {
        context.jarooSettings.edit { it[SettingsKeys.ALL_FILES_ACCESS_GRANTED] = value }
    }
}
