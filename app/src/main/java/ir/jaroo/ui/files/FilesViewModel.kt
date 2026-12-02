package ir.jaroo.ui.files

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.FileKind
import ir.jaroo.search.SearchKind
import ir.jaroo.search.SearchRanker
import ir.jaroo.search.SimilarItem
import ir.jaroo.search.SimilarState
import ir.jaroo.search.VectorCache
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BrowserMode { FILES, FOLDERS, CHANGES }

data class FilesUiState(
    val loading: Boolean = true,
    val all: List<ScannedFile> = emptyList(),
    val display: List<ScannedFile> = emptyList(),
    val folders: List<FolderSummary> = emptyList(),
    val changes: ScanChanges = ScanChanges(),
    val kind: FileKind? = null,
    val sort: FileSort = FileSort.SIZE,
    val query: String = "",
    val folder: String? = null,
    val mode: BrowserMode = BrowserMode.FILES,
    val hasPrevious: Boolean = false,
    val message: String? = null
) {
    val totalBytes: Long
        get() = all.sumOf { it.sizeBytes }

    /** Kinds actually present in this scan, so the filter row stays short. */
    val availableKinds: List<FileKind>
        get() = all.mapNotNull { file -> file.kind }
            .distinct()
            .mapNotNull { name -> FileKind.entries.firstOrNull { it.name == name } }
}

class FilesViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }

    private val trashManager by lazy {
        TrashManager(
            trashRoot = TrashManager.rootFor(application),
            repository = trashRepo,
            notifier = AndroidMediaStoreNotifier(application)
        )
    }

    private val _state = MutableStateFlow(FilesUiState())
    val state: StateFlow<FilesUiState> = _state.asStateFlow()

    private val embedding = EmbeddingProvider.engine
    private val semanticDao by lazy { db.semanticDao() }
    private val vectorCache = VectorCache()
    private val _similar = MutableStateFlow<SimilarState?>(null)
    val similar: StateFlow<SimilarState?> = _similar.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session == null) {
                _state.value = _state.value.copy(loading = false, all = emptyList(), display = emptyList())
                return@launch
            }

            val all = withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(session.id) }
            val previous = withContext(Dispatchers.IO) {
                scanRepo.getPreviousSession()?.let { fileRepo.getAllFilesBySession(it.id) }
            }

            _state.value = _state.value.copy(
                loading = false,
                all = all,
                folders = FileBrowser.folders(all),
                changes = previous?.let { FileBrowser.changes(it, all) } ?: ScanChanges(),
                hasPrevious = previous != null
            )
            recompute()
        }
    }

    fun setKind(kind: FileKind?) {
        _state.value = _state.value.copy(kind = kind)
        recompute()
    }

    fun setSort(sort: FileSort) {
        _state.value = _state.value.copy(sort = sort)
        recompute()
    }

    fun setQuery(query: String) {
        _state.value = _state.value.copy(query = query)
        recompute()
    }

    fun setFolder(folder: String?) {
        _state.value = _state.value.copy(folder = folder, mode = BrowserMode.FILES)
        recompute()
    }

    fun setMode(mode: BrowserMode) {
        _state.value = _state.value.copy(mode = mode)
    }

    fun trash(file: ScannedFile) {
        viewModelScope.launch {
            _state.value = _state.value.copy(message = null)
            val outcome = withContext(Dispatchers.IO) {
                trashManager.moveToTrash(listOf(file))
            }
            _state.value = _state.value.copy(
                message = if (outcome.moved > 0) {
                    "به سبد بازیافت منتقل شد."
                } else {
                    "انتقال به سبد ممکن نشد."
                }
            )
            if (outcome.moved > 0) load()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    /**
     * Finds indexed photos that look like [path]. The embedding model is shared
     * with the search tab, so loading it may unload the chat model to free RAM.
     */
    fun findSimilar(path: String) {
        viewModelScope.launch {
            _similar.value = SimilarState(loading = true)
            val info = ModelCatalog.defaultEmbedding
            val modelFile = File(
                getApplication<Application>().filesDir,
                "models/${info.effectiveFileName}"
            )
            if (!modelFile.isFile) {
                _similar.value = SimilarState(
                    message = "اول مدل جست‌وجو را از تب «مدل‌ها» دانلود کن."
                )
                return@launch
            }
            if (!EmbeddingProvider.ensureLoaded(modelFile.absolutePath)) {
                _similar.value = SimilarState(
                    message = "مدل جست‌وجو بالا نیامد — ${embedding.lastError ?: "دلیل نامشخص"}"
                )
                return@launch
            }

            val bytes = withContext(Dispatchers.IO) {
                val file = File(path)
                if (!file.isFile || file.length() > 40L * 1024 * 1024) {
                    null
                } else {
                    runCatching { file.readBytes() }.getOrNull()
                }
            }
            if (bytes == null) {
                _similar.value = SimilarState(message = "این عکس برای مقایسه خوانده نشد.")
                return@launch
            }

            val vector = embedding.embedImage(bytes)
            if (vector == null) {
                _similar.value = SimilarState(
                    message = "این عکس به بردار تبدیل نشد — ${embedding.lastError ?: "دلیل نامشخص"}"
                )
                return@launch
            }

            val results = withContext(Dispatchers.IO) {
                val decoded = vectorCache.get(semanticDao.all())
                SearchRanker.rankDecoded(
                    query = vector,
                    items = decoded,
                    kind = SearchKind.PHOTO,
                    limit = 12,
                    minScore = 0.2f
                )
            }.filter { it.item.path != path }
                .map {
                    SimilarItem(
                        path = it.item.path,
                        name = it.item.name,
                        mimeType = it.item.mimeType,
                        percent = it.percent
                    )
                }

            _similar.value = SimilarState(
                items = results,
                message = if (results.isEmpty()) "عکس مشابهی در ایندکس پیدا نشد." else null
            )
        }
    }

    fun clearSimilar() {
        _similar.value = null
    }

    private fun recompute() {
        val current = _state.value
        val visible = FileBrowser.visible(current.all, current.kind, current.query, current.folder)
        _state.value = current.copy(display = FileBrowser.sorted(visible, current.sort))
    }
}
