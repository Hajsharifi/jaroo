package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.dao.PhotoTagDao
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.photo.PhotoTaggingIndexer
import ir.jaroo.photo.PhotoTaggingProgress
import ir.jaroo.search.IndexState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AutoTagUiState(
    val loading: Boolean = true,
    val running: Boolean = false,
    val progress: PhotoTaggingProgress = PhotoTaggingProgress(),
    val tags: List<PhotoTagDao.TagCount> = emptyList(),
    val selectedTag: String? = null,
    val results: List<ScannedFile> = emptyList(),
    val totalPhotos: Int = 0,
    val taggedPhotos: Int = 0,
    val message: String? = null
)

class AutoTagViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val tagDao by lazy { db.photoTagDao() }
    private val embedding = EmbeddingProvider.engine
    private val indexer by lazy {
        PhotoTaggingIndexer(fileRepo, scanRepo, tagDao, embedding)
    }

    private var job: Job? = null
    private val _state = MutableStateFlow(AutoTagUiState())
    val state: StateFlow<AutoTagUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val photos = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(it.id) }
            }.orEmpty().filter { it.kind == "PHOTO" || it.mimeType?.startsWith("image/") == true }
            val tags = withContext(Dispatchers.IO) { tagDao.tagCounts() }
            val tagged = withContext(Dispatchers.IO) { tagDao.countDistinctPaths() }
            _state.value = _state.value.copy(
                loading = false,
                totalPhotos = photos.size,
                taggedPhotos = tagged,
                tags = tags
            )
            _state.value.selectedTag?.let { selectTag(it) }
        }
    }

    fun start() {
        if (job?.isActive == true) return
        val info = ModelCatalog.defaultEmbedding
        val modelFile = File(
            getApplication<Application>().filesDir,
            "models/${info.effectiveFileName}"
        )
        if (!modelFile.isFile) {
            _state.value = _state.value.copy(
                message = "اول مدل جست‌وجو را از تب «مدل‌ها» دانلود کن."
            )
            return
        }

        job = viewModelScope.launch {
            _state.value = _state.value.copy(
                running = true,
                message = null,
                progress = PhotoTaggingProgress(state = IndexState.LOADING)
            )
            if (!EmbeddingProvider.ensureLoaded(modelFile.absolutePath)) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = _state.value.progress.copy(state = IndexState.ERROR),
                    message = "مدل جست‌وجو بالا نیامد — ${embedding.lastError ?: "دلیل نامشخص"}"
                )
                return@launch
            }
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
                        "عکسی برای برچسب‌گذاری نیست."
                    } else {
                        "${summary.tagged} عکس برچسب خورد" +
                            if (summary.failed > 0) " (${summary.failed} ناموفق)" else ""
                    }
                )
                refresh()
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = _state.value.progress.copy(state = IndexState.ERROR),
                    message = "برچسب‌گذاری متوقف شد: ${t.message ?: "دلیل نامشخص"}"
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

    fun selectTag(tag: String) {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val files = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(it.id) }
            }.orEmpty()
            val paths = withContext(Dispatchers.IO) { tagDao.pathsForTag(tag) }.toSet()
            _state.value = _state.value.copy(
                selectedTag = tag,
                results = files.filter { it.path in paths },
                message = if (paths.isEmpty()) "برای این برچسب عکسی نیست." else null
            )
        }
    }
}
