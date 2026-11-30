package ir.jaroo.ui.models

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
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L
)

data class ModelsUiState(
    val rows: List<ModelRow> = emptyList(),
    val message: String? = null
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
                    is DownloadState.Completed -> {
                        update(info.id) { it.copy(downloading = false, installed = true, progress = 1f) }
                        store.activate(info)
                        refresh()
                        _state.value = _state.value.copy(
                            message = "«${info.displayName}» دانلود و فعال شد."
                        )
                    }
                    is DownloadState.Failed -> {
                        update(info.id) { it.copy(downloading = false) }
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

    private fun update(id: String, block: (ModelRow) -> ModelRow) {
        _state.value = _state.value.copy(
            rows = _state.value.rows.map { if (it.info.id == id) block(it) else it }
        )
    }

    private fun onWifi(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
