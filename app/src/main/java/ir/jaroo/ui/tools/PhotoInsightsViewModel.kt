package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.photo.AndroidPhotoInsightsExtractor
import ir.jaroo.photo.PhotoInsightsIndexer
import ir.jaroo.photo.PhotoInsightsProgress
import ir.jaroo.search.IndexState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhotoInsightsUiState(
    val loading: Boolean = true,
    val running: Boolean = false,
    val progress: PhotoInsightsProgress = PhotoInsightsProgress(),
    val totalPhotos: Int = 0,
    val analyzed: Int = 0,
    val screenshots: Int = 0,
    val camera: Int = 0,
    val withLocation: Int = 0,
    val message: String? = null
)

class PhotoInsightsViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val metadataDao by lazy { db.photoMetadataDao() }
    private val indexer by lazy {
        PhotoInsightsIndexer(
            fileRepository = fileRepo,
            scanRepository = scanRepo,
            metadataDao = metadataDao,
            extractor = AndroidPhotoInsightsExtractor()
        )
    }

    private var job: Job? = null
    private val _state = MutableStateFlow(PhotoInsightsUiState())
    val state: StateFlow<PhotoInsightsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val photos = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(it.id) }
            }.orEmpty().filter { it.kind == "PHOTO" || it.mimeType?.startsWith("image/") == true }
            val metadata = withContext(Dispatchers.IO) { metadataDao.all() }
            _state.value = _state.value.copy(
                loading = false,
                totalPhotos = photos.size,
                analyzed = metadata.size,
                screenshots = metadata.count { it.source == "SCREENSHOT" },
                camera = metadata.count { it.source == "CAMERA" },
                withLocation = metadata.count { it.latitude != null && it.longitude != null }
            )
        }
    }

    fun start() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(
                running = true,
                message = null,
                progress = PhotoInsightsProgress(state = IndexState.LOADING)
            )
            try {
                val summary = indexer.run(
                    onProgress = { progress ->
                        _state.value = _state.value.copy(progress = progress)
                    }
                )
                _state.value = _state.value.copy(
                    running = false,
                    progress = _state.value.progress.copy(state = IndexState.DONE),
                    message = if (summary.total == 0) {
                        "همهٔ عکس‌ها از قبل تحلیل شده‌اند."
                    } else {
                        "${summary.added} عکس تحلیل شد" +
                            if (summary.failed > 0) " (${summary.failed} ناموفق)" else ""
                    }
                )
                refresh()
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = _state.value.progress.copy(state = IndexState.ERROR),
                    message = "تحلیل عکس‌ها متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun stop() {
        job?.cancel()
        _state.value = _state.value.copy(
            running = false,
            progress = _state.value.progress.copy(state = IndexState.PAUSED),
            message = "متوقف شد؛ هر وقت خواستی ادامه بده."
        )
    }
}
