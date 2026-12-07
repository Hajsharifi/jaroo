package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.photo.AndroidFaceDetectorProvider
import ir.jaroo.photo.FaceClusteringIndexer
import ir.jaroo.photo.FaceProgress
import ir.jaroo.search.IndexState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class FaceClusterView(
    val id: Int,
    val count: Int,
    val paths: List<String>,
    val representativePath: String,
    val name: String? = null
)

data class FaceClustersUiState(
    val loading: Boolean = true,
    val running: Boolean = false,
    val progress: FaceProgress = FaceProgress(),
    val clusters: List<FaceClusterView> = emptyList(),
    val selectedCluster: Int? = null,
    val results: List<ScannedFile> = emptyList(),
    val totalFaces: Int = 0,
    val message: String? = null
)

class FaceClustersViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val faceDao by lazy { db.faceSampleDao() }
    private val faceClusterDao by lazy { db.faceClusterDao() }
    private val embedding = EmbeddingProvider.engine
    private val indexer by lazy {
        FaceClusteringIndexer(
            fileRepository = fileRepo,
            scanRepository = scanRepo,
            faceDao = faceDao,
            detector = AndroidFaceDetectorProvider(),
            embedder = embedding
        )
    }

    private var job: Job? = null
    private val _state = MutableStateFlow(FaceClustersUiState())
    val state: StateFlow<FaceClustersUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val samples = withContext(Dispatchers.IO) { faceDao.all() }
            val names = withContext(Dispatchers.IO) { faceClusterDao.all() }
                .associate { it.clusterId to it.name }
            val clusters = samples
                .filter { it.clusterId >= 0 }
                .groupBy { it.clusterId }
                .map { (id, list) ->
                    val paths = list.map { it.path }.distinct()
                    FaceClusterView(
                        id = id,
                        count = paths.size,
                        paths = paths,
                        representativePath = paths.first(),
                        name = names[id]
                    )
                }
                .sortedByDescending { it.count }
            _state.value = _state.value.copy(
                loading = false,
                totalFaces = samples.size,
                clusters = clusters
            )
            _state.value.selectedCluster?.let { selectCluster(it) }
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
                progress = FaceProgress(state = IndexState.LOADING)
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
                    message = if (summary.faces == 0) {
                        "چهره‌ای پیدا نشد."
                    } else {
                        "${summary.faces} چهره در ${summary.clusters} گروه پیدا شد."
                    }
                )
                refresh()
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = _state.value.progress.copy(state = IndexState.ERROR),
                    message = "تحلیل چهره‌ها متوقف شد: ${t.message ?: "دلیل نامشخص"}"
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

    fun selectCluster(id: Int) {
        viewModelScope.launch {
            val samples = withContext(Dispatchers.IO) { faceDao.all() }
            val paths = samples.filter { it.clusterId == id }.map { it.path }.toSet()
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val files = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(it.id) }
            }.orEmpty()
            _state.value = _state.value.copy(
                selectedCluster = id,
                results = files.filter { it.path in paths },
                message = if (paths.isEmpty()) "برای این گروه عکسی نیست." else null
            )
        }
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedCluster = null, results = emptyList())
    }

    /** Rename a cluster; an empty name clears it. */
    fun renameCluster(id: Int, name: String) {
        viewModelScope.launch {
            val trimmed = name.trim()
            withContext(Dispatchers.IO) {
                if (trimmed.isEmpty()) {
                    faceClusterDao.delete(id)
                } else {
                    faceClusterDao.upsert(
                        ir.jaroo.data.db.entity.FaceCluster(clusterId = id, name = trimmed)
                    )
                }
            }
            refresh()
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                faceDao.clear()
                faceClusterDao.all().forEach { faceClusterDao.delete(it.clusterId) }
            }
            _state.value = _state.value.copy(
                selectedCluster = null,
                results = emptyList(),
                message = "همهٔ نمونه‌های چهره حذف شدند."
            )
            refresh()
        }
    }
}
