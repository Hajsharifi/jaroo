package ir.jaroo.ui.models

import android.app.ActivityManager
import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.DownloadState
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.ai.ModelInfo
import ir.jaroo.ai.ModelManager
import ir.jaroo.ai.ModelStore
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.util.toPersianDigits
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/** One catalog entry as the Model Hub renders it. */
data class ModelRow(
    val info: ModelInfo,
    val installed: Boolean,
    val active: Boolean,
    val downloading: Boolean = false,
    val verifying: Boolean = false,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L
)

data class ModelsUiState(
    val rows: List<ModelRow> = emptyList(),
    val message: String? = null,
    /** Id of the model currently being tested, so its card can show progress. */
    val testingId: String? = null,
    /** Result of the last test, shown in a dialog the user cannot miss. */
    val testResult: String? = null
)

class ModelsViewModel(application: Application) : AndroidViewModel(application) {

    private val settings by lazy { SettingsRepository(application) }

    private val store by lazy {
        val dir = File(application.filesDir, "models")
        ModelStore(
            modelsDir = dir,
            settings = settings,
            manager = ModelManager(dir, wifiAvailable = ::onWifi)
        )
    }

    private val jobs = mutableMapOf<String, Job>()

    private val _state = MutableStateFlow(ModelsUiState())
    val state: StateFlow<ModelsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val active = settings.activeModelId.first()
            val previous = _state.value.rows.associateBy { it.info.id }
            _state.value = _state.value.copy(
                rows = ModelCatalog.all.map { info ->
                    val old = previous[info.id]
                    ModelRow(
                        info = info,
                        installed = store.isInstalled(info),
                        active = info.id == active,
                        downloading = old?.downloading == true,
                        progress = old?.progress ?: 0f,
                        downloadedBytes = old?.downloadedBytes ?: 0L
                    )
                }
            )
        }
    }

    fun download(info: ModelInfo) {
        if (jobs[info.id]?.isActive == true) return
        val memory = getApplication<Application>().getSystemService(ActivityManager::class.java)
        val infoMemory = ActivityManager.MemoryInfo()
        memory?.getMemoryInfo(infoMemory)
        val deviceGb = (infoMemory.totalMem / (1024.0 * 1024 * 1024)).toInt()
        if (info.requiredRamGb > 0 && deviceGb in 1 until info.requiredRamGb) {
            _state.value = _state.value.copy(
                message = "این مدل حدود ${info.requiredRamGb.toPersianDigits()} گیگ رم " +
                    "می‌خواهد؛ گوشی ${deviceGb.toPersianDigits()} گیگ دارد."
            )
            return
        }
        jobs[info.id] = viewModelScope.launch {
            store.download(info).collect { state ->
                when (state) {
                    is DownloadState.Progress -> update(info.id) {
                        it.copy(
                            downloading = true,
                            downloadedBytes = state.bytesRead,
                            progress = if (state.totalBytes > 0) {
                                (state.bytesRead.toFloat() / state.totalBytes).coerceIn(0f, 1f)
                            } else 0f
                        )
                    }
                    is DownloadState.Verifying -> update(info.id) {
                        it.copy(
                            downloading = true,
                            verifying = true,
                            progress = 1f,
                            downloadedBytes = state.bytesRead
                        )
                    }
                    is DownloadState.Completed -> {
                        update(info.id) {
                            it.copy(
                                downloading = false,
                                verifying = false,
                                installed = true,
                                progress = 1f
                            )
                        }
                        store.activate(info)
                        refresh()
                        _state.value = _state.value.copy(
                            message = "«${info.displayName}» دانلود و فعال شد."
                        )
                    }
                    is DownloadState.Failed -> {
                        update(info.id) { it.copy(downloading = false, verifying = false) }
                        _state.value = _state.value.copy(message = state.message)
                    }
                }
            }
        }
    }

    fun cancelDownload(info: ModelInfo) {
        jobs.remove(info.id)?.cancel()
        update(info.id) { it.copy(downloading = false) }
        _state.value = _state.value.copy(
            message = "دانلود متوقف شد؛ نیمهٔ ذخیره‌شده برای ادامه نگه داشته شد."
        )
    }

    fun activate(info: ModelInfo) {
        if (info.isEmbedding) {
            _state.value = _state.value.copy(
                message = "این مدل برای جست‌وجو است؛ از تب «جست‌وجو» استفاده می‌شود و فعال‌سازی دستی لازم ندارد."
            )
            return
        }
        viewModelScope.launch {
            if (!store.isInstalled(info)) {
                _state.value = _state.value.copy(message = "اول مدل را دانلود کن.")
                return@launch
            }
            store.activate(info)
            refresh()
            _state.value = _state.value.copy(message = "مدل فعال: ${info.displayName}")
        }
    }

    fun delete(info: ModelInfo) {
        viewModelScope.launch {
            val deleted = store.delete(info)
            refresh()
            _state.value = _state.value.copy(
                message = if (deleted) "«${info.displayName}» حذف شد." else "حذف مدل ممکن نشد."
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun dismissTestResult() {
        _state.value = _state.value.copy(testResult = null)
    }

    /**
     * Loads the model in a throwaway engine and asks one short question. This is
     * the on-device diagnostic: if loading or generation fails, the exact reason
     * (normally the native exception) lands in the message card.
     */
    fun testModel(info: ModelInfo) {
        if (info.isEmbedding) {
            testEmbedding(info)
            return
        }
        val key = "test:${info.id}"
        if (jobs[key]?.isActive == true) return
        _state.value = _state.value.copy(testingId = info.id)
        jobs[key] = viewModelScope.launch {
            _state.value = _state.value.copy(message = "در حال آزمایش «${info.displayName}»…")
            val engine = ir.jaroo.ai.EngineProvider.engine
            try {
                if (!ir.jaroo.ai.EngineProvider.ensureLoaded(store.file(info).absolutePath)) {
                    _state.value = _state.value.copy(
                        message = "آزمایش ناموفق — ${engine.lastError ?: "موتور بالا نیامد"}"
                    )
                    return@launch
                }

                val answer = StringBuilder()
                var failure: String? = null
                engine.generate(
                    "سلام! در یک جمله بگو چه کاری می‌توانی انجام دهی.",
                    ir.jaroo.ai.GenParams(maxTokens = 64)
                ).collect { event ->
                    when (event) {
                        is ir.jaroo.ai.GenEvent.Token -> answer.append(event.text)
                        is ir.jaroo.ai.GenEvent.Error -> failure = event.message
                        is ir.jaroo.ai.GenEvent.Done -> Unit
                    }
                }

                _state.value = _state.value.copy(
                    message = when {
                        failure != null -> "خطای مدل — $failure"
                        answer.isBlank() -> "مدل پاسخ نداد."
                        else -> "آزمایش موفق (${engine.backendName}) — ${answer.toString().take(160)}"
                    }
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(message = "آزمایش ناموفق — ${t.message}")
            } finally {
                // Keep the engine resident: it is shared with the chat screen.
                _state.value = _state.value.copy(
                    testingId = null,
                    testResult = _state.value.message
                )
            }
        }
    }

    /**
     * Proves the embedding model actually separates meanings on this phone:
     * two sentences about a sunset should be closer than a shopping invoice.
     */
    private fun testEmbedding(info: ModelInfo) {
        val key = "test:${info.id}"
        if (jobs[key]?.isActive == true) return
        _state.value = _state.value.copy(testingId = info.id)
        jobs[key] = viewModelScope.launch {
            _state.value = _state.value.copy(message = "در حال آزمایش «${info.displayName}»…")
            val engine = ir.jaroo.ai.EmbeddingProvider.engine
            try {
                if (!ir.jaroo.ai.EmbeddingProvider.ensureLoaded(store.file(info).absolutePath)) {
                    _state.value = _state.value.copy(
                        message = "آزمایش ناموفق — ${engine.lastError ?: "موتور جست‌وجو بالا نیامد"}"
                    )
                    return@launch
                }
                val first = engine.embedText("عکس غروب کنار دریا")
                val related = engine.embedText("غروب آفتاب روی ساحل")
                val unrelated = engine.embedText("فاکتور خرید فروشگاه")

                if (first == null || related == null || unrelated == null) {
                    _state.value = _state.value.copy(
                        message = "آزمایش ناموفق — ${engine.lastError ?: "بردار ساخته نشد"}"
                    )
                    return@launch
                }

                val near = ir.jaroo.ai.cosineSimilarity(first, related)
                val far = ir.jaroo.ai.cosineSimilarity(first, unrelated)
                val nearPercent = (near.coerceIn(0f, 1f) * 100).toInt().toPersianDigits()
                val farPercent = (far.coerceIn(0f, 1f) * 100).toInt().toPersianDigits()

                _state.value = _state.value.copy(
                    message = if (near > far) {
                        "آزمایش موفق (${engine.backendName}) — دو جملهٔ هم‌معنا $nearPercent٪ شبیه‌اند، " +
                            "جملهٔ بی‌ربط $farPercent٪. مدل آمادهٔ جست‌وجوست."
                    } else {
                        "مدل بالا آمد ولی ترتیب شباهت درست نبود ($nearPercent٪ در برابر $farPercent٪). " +
                            "جست‌وجو را امتحان کن؛ اگر نتیجه بی‌ربط بود خبر بده."
                    }
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(message = "آزمایش ناموفق — ${t.message}")
            } finally {
                _state.value = _state.value.copy(
                    testingId = null,
                    testResult = _state.value.message
                )
            }
        }
    }

    private fun update(id: String, block: (ModelRow) -> ModelRow) {
        _state.value = _state.value.copy(
            rows = _state.value.rows.map { if (it.info.id == id) block(it) else it }
        )
    }

    private fun onWifi(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return unmetered && (
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            )
    }
}
