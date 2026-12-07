package ir.jaroo.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.ai.ModelManager
import ir.jaroo.data.BackupManager
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.TagRefilter
import ir.jaroo.service.ScanReminder
import ir.jaroo.util.CrashReporter
import ir.jaroo.util.CsvExporter
import ir.jaroo.util.StorageReportHtml
import ir.jaroo.scan.detect.TagConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.system.exitProcess

data class SettingsUiState(
    val minDuplicateKb: Int = 256,
    val screenshotDays: Int = 30,
    val downloadDays: Int = 90,
    val archiveDays: Int = 180,
    val largeFileMb: Int = 100,
    val blurPreset: Int = 100,
    val includeHidden: Boolean = false,
    val activeModelId: String = "",
    val modelInstalled: Boolean = false,
    val themeMode: Int = 0,
    val indexDimension: Int = 256,
    val scanReminderEnabled: Boolean = false,
    val scanReminderDays: Int = 7,
    val periodicScanEnabled: Boolean = false,
    val pinEnabled: Boolean = false,
    val message: String? = null,
    val busy: Boolean = false,
    val lastCrash: String? = null
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val settings by lazy { SettingsRepository(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val semanticDao by lazy { db.semanticDao() }
    private val refilter by lazy { TagRefilter(fileRepo, scanRepo) }

    private val modelManager by lazy {
        ModelManager(File(application.filesDir, "models"))
    }

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val minKb = (settings.minFileSize.first() / 1024).toInt()
            val shot = settings.screenshotMaxAgeDays.first()
            val down = settings.downloadMaxAgeDays.first()
            val archive = settings.archiveMaxAgeDays.first()
            val largeMb = (settings.largeFileThreshold.first() / (1024 * 1024)).toInt()
            val blur = settings.blurThreshold.first().toInt()
            val hidden = settings.includeHiddenFiles.first()
            val modelId = settings.activeModelId.first()
            val theme = settings.themeMode.first()
            val dimension = settings.indexDimension.first()
            val reminderEnabled = settings.scanReminderEnabled.first()
            val reminderDays = settings.scanReminderDays.first()
            val periodicScan = settings.periodicScanEnabled.first()
            val pinEnabled = settings.appPinEnabled.first()

            _state.value = SettingsUiState(
                minDuplicateKb = minKb,
                screenshotDays = shot,
                downloadDays = down,
                archiveDays = archive,
                largeFileMb = largeMb,
                blurPreset = blur,
                includeHidden = hidden,
                activeModelId = modelId,
                modelInstalled = modelId.isNotBlank() && modelManager.isInstalled(modelId),
                themeMode = theme,
                indexDimension = dimension,
                scanReminderEnabled = reminderEnabled,
                scanReminderDays = reminderDays,
                periodicScanEnabled = periodicScan,
                pinEnabled = pinEnabled,
                lastCrash = CrashReporter.lastCrash(application)
            )
        }
    }

    fun setMinDuplicateKb(value: Int) = update { it.copy(minDuplicateKb = value) }
    fun setScreenshotDays(value: Int) = update { it.copy(screenshotDays = value) }
    fun setDownloadDays(value: Int) = update { it.copy(downloadDays = value) }
    fun setArchiveDays(value: Int) = update { it.copy(archiveDays = value) }
    fun setLargeFileMb(value: Int) = update { it.copy(largeFileMb = value) }
    fun setBlurPreset(value: Int) = update { it.copy(blurPreset = value) }
    fun setIncludeHidden(value: Boolean) = update { it.copy(includeHidden = value) }

    fun setThemeMode(value: Int) {
        _state.value = _state.value.copy(themeMode = value)
        viewModelScope.launch { settings.setThemeMode(value) }
    }

    /**
     * Changing the embedding width makes the old vectors incomparable, so the
     * index is cleared and rebuilt at the new quality. Files are untouched.
     */
    fun setIndexDimension(value: Int) {
        if (value == _state.value.indexDimension) return
        _state.value = _state.value.copy(indexDimension = value)
        EmbeddingProvider.engine.setOutputSize(value)
        viewModelScope.launch {
            settings.setIndexDimension(value)
            withContext(Dispatchers.IO) { semanticDao.clear() }
            _state.value = _state.value.copy(
                message = "کیفیت ایندکس عوض شد؛ ایندکس پاک شد و با اجرای بعدی دوباره ساخته می‌شود."
            )
        }
    }

    fun setScanReminder(enabled: Boolean) {
        _state.value = _state.value.copy(scanReminderEnabled = enabled)
        viewModelScope.launch {
            settings.setScanReminderEnabled(enabled)
            ScanReminder.schedule(
                getApplication(),
                enabled,
                _state.value.scanReminderDays
            )
            _state.value = _state.value.copy(
                message = if (enabled) {
                    "یادآور اسکن روشن شد."
                } else {
                    "یادآور اسکن خاموش شد."
                }
            )
        }
    }

    /** Sets or replaces the PIN. At least 4 digits. */
    fun enablePin(pin: String) {
        val clean = pin.trim()
        if (clean.length < 4) {
            _state.value = _state.value.copy(message = "PIN باید حداقل ۴ رقم باشد.")
            return
        }
        viewModelScope.launch {
            settings.setAppPin(clean)
            _state.value = _state.value.copy(
                pinEnabled = true,
                message = "قفل برنامه فعال شد."
            )
        }
    }

    /** Clears the PIN; requires the current one. */
    fun disablePin(pin: String) {
        viewModelScope.launch {
            val ok = runCatching { settings.verifyAppPin(pin.trim()) }.getOrDefault(false)
            if (ok) {
                settings.clearAppPin()
                _state.value = _state.value.copy(
                    pinEnabled = false,
                    message = "قفل برنامه غیرفعال شد."
                )
            } else {
                _state.value = _state.value.copy(message = "PIN اشتباه است.")
            }
        }
    }

    fun setPeriodicScan(enabled: Boolean) {
        _state.value = _state.value.copy(periodicScanEnabled = enabled)
        viewModelScope.launch {
            settings.setPeriodicScanEnabled(enabled)
            _state.value = _state.value.copy(
                message = if (enabled) {
                    "اسکن خودکار روشن شد؛ اگر اسکن پشت‌سرهم به‌موقع انجام شود، خودبه‌خود اسکن می‌کند."
                } else {
                    "اسکن خودکار خاموش شد."
                }
            )
        }
    }

    fun setScanReminderDays(days: Int) {
        _state.value = _state.value.copy(scanReminderDays = days)
        viewModelScope.launch {
            settings.setScanReminderDays(days)
            if (_state.value.scanReminderEnabled) {
                ScanReminder.schedule(getApplication(), true, days)
            }
        }
    }

    fun exportHtml(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val session = scanRepo.getLatestSession() ?: return@runCatching false
                    val files = fileRepo.getAllFilesBySession(session.id)
                    val byKind = files
                        .groupBy { it.kind ?: "OTHER" }
                        .map { (kind, list) ->
                            StorageReportHtml.Row(
                                label = kindLabel(kind),
                                bytes = list.sumOf { it.sizeBytes }
                            )
                        }
                        .sortedByDescending { it.bytes }
                    val total = files.sumOf { it.sizeBytes }
                    val free = runCatching {
                        android.os.StatFs(
                            android.os.Environment.getExternalStorageDirectory().absolutePath
                        ).availableBytes
                    }.getOrDefault(0L)
                    val html = StorageReportHtml.build(
                        generatedAtMs = System.currentTimeMillis(),
                        totalBytes = total,
                        freeBytes = free,
                        categories = byKind,
                        apps = emptyList()
                    )
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri)
                        ?.use { it.write(html.toByteArray(Charsets.UTF_8)) }
                        ?: return@runCatching false
                    true
                }.getOrDefault(false)
            }
            _state.value = _state.value.copy(
                busy = false,
                message = if (ok) {
                    "گزارش HTML ذخیره شد."
                } else {
                    "ذخیرهٔ گزارش ناموفق بود؛ اول یک اسکن انجام بده."
                }
            )
        }
    }

    private fun kindLabel(kind: String): String = when (kind) {
        "PHOTO" -> "عکس"
        "VIDEO" -> "ویدیو"
        "AUDIO" -> "صدا"
        "DOCUMENT" -> "سند"
        "ARCHIVE" -> "آرشیو"
        "APK" -> "برنامهٔ نصب"
        else -> "سایر"
    }

    fun exportCsv(uri: Uri) {        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val session = scanRepo.getLatestSession() ?: return@runCatching false
                    val files = fileRepo.getAllFilesBySession(session.id)
                    val text = CsvExporter.render(files)
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri)
                        ?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: return@runCatching false
                    true
                }.getOrDefault(false)
            }
            _state.value = _state.value.copy(
                busy = false,
                message = if (ok) {
                    "خروجی CSV ذخیره شد."
                } else {
                    "ذخیرهٔ CSV ناموفق بود؛ اول یک اسکن انجام بده."
                }
            )
        }
    }

    private fun update(transform: (SettingsUiState) -> SettingsUiState) {
        val next = transform(_state.value)
        _state.value = next
        viewModelScope.launch {
            settings.setMinFileSize(next.minDuplicateKb.toLong() * 1024)
            settings.setScreenshotMaxAgeDays(next.screenshotDays)
            settings.setDownloadMaxAgeDays(next.downloadDays)
            settings.setArchiveMaxAgeDays(next.archiveDays)
            settings.setLargeFileThreshold(next.largeFileMb.toLong() * 1024 * 1024)
            settings.setBlurThreshold(next.blurPreset.toFloat())
            settings.setIncludeHiddenFiles(next.includeHidden)

            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session != null) {
                withContext(Dispatchers.IO) {
                    refilter.refilter(
                        session.id,
                        TagConfig(
                            screenshotMaxAgeDays = next.screenshotDays,
                            downloadMaxAgeDays = next.downloadDays,
                            archiveMaxAgeDays = next.archiveDays,
                            largeFileBytes = next.largeFileMb.toLong() * 1024 * 1024,
                            blurThreshold = next.blurPreset.toDouble()
                        )
                    )
                }
                _state.value = _state.value.copy(message = "آستانه‌ها ذخیره و روی نتیجهٔ اسکن اعمال شد")
            }
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val result = withContext(Dispatchers.IO) {
                try {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: return@withContext "خواندن فایل ممکن نشد"
                    modelManager.importStream("side-loaded", input)
                    "مدل نصب شد"
                } catch (t: Throwable) {
                    "نصب مدل ناموفق: ${t.message}"
                }
            }
            if (result == "مدل نصب شد") {
                settings.setActiveModelId("side-loaded")
                _state.value = _state.value.copy(
                    busy = false,
                    message = result,
                    activeModelId = "side-loaded",
                    modelInstalled = true
                )
            } else {
                _state.value = _state.value.copy(busy = false, message = result)
            }
        }
    }

    fun downloadDefaultModel() {
        _state.value = _state.value.copy(
            message = "دانلود و فعال‌سازی مدل‌ها از تب «مدل‌ها» انجام می‌شود."
        )
    }

    fun catalogSummary(): String {
        val model = ModelCatalog.default
        return "${model.displayName} · ${model.sizeBytes / (1024 * 1024)} مگابایت · ${model.license}"
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun clearCrash() {
        CrashReporter.clear(getApplication<Application>())
        _state.value = _state.value.copy(lastCrash = null)
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val ok = withContext(Dispatchers.IO) {
                BackupManager(getApplication<Application>(), db).exportTo(uri)
            }
            _state.value = _state.value.copy(
                busy = false,
                message = if (ok) {
                    "پشتیبان ذخیره شد (اسکن، ایندکس و سبد). مدل‌ها شامل نمی‌شوند."
                } else {
                    "ذخیرهٔ پشتیبان ناموفق بود."
                }
            )
        }
    }

    /** Restores the database and restarts the process so Room reopens it. */
    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val ok = withContext(Dispatchers.IO) {
                BackupManager(getApplication<Application>(), db).importFrom(uri)
            }
            if (!ok) {
                _state.value = _state.value.copy(
                    busy = false,
                    message = "بازیابی ناموفق بود؛ فایل انتخاب‌شده پشتیبان معتبر جارو نیست."
                )
                return@launch
            }
            _state.value = _state.value.copy(
                busy = false,
                message = "بازیابی انجام شد؛ برنامه بسته می‌شود. دوباره بازش کن."
            )
            delay(2000)
            exitProcess(0)
        }
    }
}