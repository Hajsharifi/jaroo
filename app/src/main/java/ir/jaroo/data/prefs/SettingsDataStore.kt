package ir.jaroo.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

/** Typed preference keys for Jaroo settings. */
object SettingsKeys {
    val MIN_FILE_SIZE = longPreferencesKey("min_file_size")
    val SCREENSHOT_MAX_AGE_DAYS = intPreferencesKey("screenshot_max_age_days")
    val DOWNLOAD_MAX_AGE_DAYS = intPreferencesKey("download_max_age_days")
    val ARCHIVE_MAX_AGE_DAYS = intPreferencesKey("archive_max_age_days")
    val LARGE_FILE_THRESHOLD = longPreferencesKey("large_file_threshold")
    val BLUR_THRESHOLD = floatPreferencesKey("blur_threshold")
    val INCLUDE_HIDDEN_FILES = booleanPreferencesKey("include_hidden_files")
    val EXCLUDED_PATHS = stringSetPreferencesKey("excluded_paths")
    val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
    val MODEL_DOWNLOAD_URL = stringPreferencesKey("model_download_url")
    val MODEL_CHECKSUM = stringPreferencesKey("model_checksum")
    val AUTO_PURGE_DAYS = intPreferencesKey("auto_purge_days")
    val AUTO_PURGE_ENABLED = booleanPreferencesKey("auto_purge_enabled")
    val THEME_MODE = intPreferencesKey("theme_mode")
    val PINNED_PATHS = stringSetPreferencesKey("pinned_paths")
    val SEARCH_HISTORY = stringPreferencesKey("search_history")
    val SAVED_SEARCHES = stringPreferencesKey("saved_searches")
    val INDEX_DIMENSION = intPreferencesKey("index_dimension")
    val SCAN_REMINDER_ENABLED = booleanPreferencesKey("scan_reminder_enabled")
    val SCAN_REMINDER_DAYS = intPreferencesKey("scan_reminder_days")
    val PERIODIC_SCAN_ENABLED = booleanPreferencesKey("periodic_scan_enabled")
    val APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
    val APP_PIN_ENABLED = booleanPreferencesKey("app_pin_enabled")
    val TRASH_REMINDER_ENABLED = booleanPreferencesKey("trash_reminder_enabled")
    val TRASH_REMINDER_LAST_AT = longPreferencesKey("trash_reminder_last_at")
    val FIRST_RUN_COMPLETE = booleanPreferencesKey("first_run_complete")
    val ALL_FILES_ACCESS_GRANTED = booleanPreferencesKey("all_files_access_granted")
    val SCAN_PHASE = stringPreferencesKey("scan_phase")
    val SCAN_PHASE_FRACTION = floatPreferencesKey("scan_phase_fraction")
    val SCAN_FILES_SEEN = intPreferencesKey("scan_files_seen")
    val SCAN_TOTAL_FILES = intPreferencesKey("scan_total_files")
    val SCAN_BYTES = longPreferencesKey("scan_bytes")
    val SCAN_CURRENT_PATH = stringPreferencesKey("scan_current_path")
    val SCAN_PAUSED = booleanPreferencesKey("scan_paused")
    val SCAN_SAVED_AT = longPreferencesKey("scan_saved_at")
}

/** Default values for every setting. */
object SettingsDefaults {
    const val MIN_FILE_SIZE = 262_144L
    const val SCREENSHOT_MAX_AGE_DAYS = 30
    const val DOWNLOAD_MAX_AGE_DAYS = 90
    const val ARCHIVE_MAX_AGE_DAYS = 180
    const val LARGE_FILE_THRESHOLD = 104_857_600L
    const val BLUR_THRESHOLD = 100.0f
    const val INCLUDE_HIDDEN_FILES = false
    const val AUTO_PURGE_DAYS = 30
    const val AUTO_PURGE_ENABLED = false
    const val THEME_MODE = 0
    const val INDEX_DIMENSION = 256
    const val SCAN_REMINDER_ENABLED = false
    const val SCAN_REMINDER_DAYS = 7
    const val PERIODIC_SCAN_ENABLED = false
    const val TRASH_REMINDER_ENABLED = true
    const val APP_PIN_ENABLED = false
    const val TRASH_REMINDER_LAST_AT = 0L
    const val FIRST_RUN_COMPLETE = false
    const val ALL_FILES_ACCESS_GRANTED = false
}

const val JAROO_SETTINGS_DATA_STORE = "jaroo_settings"

/** DataStore delegate property, created once per process. */
val Context.jarooSettings by preferencesDataStore(name = JAROO_SETTINGS_DATA_STORE)
