package ir.jaroo.ui.files

import android.app.Application
import android.content.Intent
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.photo.PhotoSource
import ir.jaroo.scan.FileKind
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.search.MetadataFilter
import ir.jaroo.search.MetadataQuery
import ir.jaroo.search.MetadataQueryParser
import ir.jaroo.search.SearchKind
import ir.jaroo.search.SearchRanker
import ir.jaroo.storage.FolderGrowth
import ir.jaroo.storage.FolderGrowthCalculator
import ir.jaroo.search.SimilarItem
import ir.jaroo.search.SimilarState
import ir.jaroo.search.VectorCache
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import ir.jaroo.ui.category.DuplicateGroups
import ir.jaroo.util.FileActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    val growth: List<FolderGrowth> = emptyList(),
    val kind: FileKind? = null,
    val sort: FileSort = FileSort.SIZE,
    val query: String = "",
    val folder: String? = null,
    val mode: BrowserMode = BrowserMode.FILES,
    val hasPrevious: Boolean = false,
    val pinnedPaths: Set<String> = emptySet(),
    val selectedIds: Set<Long> = emptySet(),
    val lastTrashIds: List<Long> = emptyList(),
    val sourceFilter: PhotoSource? = null,
    val sourcePaths: Map<String, Set<String>> = emptyMap(),
    val smartSearch: Boolean = false,
    val parsedQuery: MetadataQuery? = null,
    val qualityByPath: Map<String, Int> = emptyMap(),
    val duplicatePaths: Set<String> = emptySet(),
    val message: String? = null
) {
    val totalBytes: Long
        get() = all.sumOf { it.sizeBytes }

    val selectedFiles: List<ScannedFile>
        get() = display.filter { it.id in selectedIds }

    val selectionMode: Boolean
        get() = selectedIds.isNotEmpty()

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
    private val settings by lazy { SettingsRepository(application) }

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
            val pinned = runCatching { settings.pinnedPaths.first() }.getOrDefault(emptySet())
            val metadata = withContext(Dispatchers.IO) { db.photoMetadataDao().all() }
            val sourcePaths = metadata
                .filter { !it.source.isNullOrBlank() }
                .groupBy { it.source!! }
                .mapValues { entry -> entry.value.mapTo(mutableSetOf()) { it.path } }
            val qualityByPath = metadata.mapNotNull { meta ->
                meta.qualityScore?.let { meta.path to it }
            }.toMap()
            val duplicatePaths = withContext(Dispatchers.Default) {
                DuplicateGroups.build(all, FileCategory.DUPLICATE_EXACT.name)
                    .flatMap { group -> group.members }
                    .mapTo(mutableSetOf()) { it.path }
            }

            _state.value = _state.value.copy(
                loading = false,
                all = all,
                folders = FileBrowser.folders(all),
                changes = previous?.let { FileBrowser.changes(it, all) } ?: ScanChanges(),
                growth = withContext(Dispatchers.Default) {
                    FolderGrowthCalculator.compare(previous.orEmpty(), all)
                },
                hasPrevious = previous != null,
                pinnedPaths = pinned,
                sourcePaths = sourcePaths,
                qualityByPath = qualityByPath,
                duplicatePaths = duplicatePaths,
                selectedIds = _state.value.selectedIds.filter { id -> all.any { it.id == id } }.toSet()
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
        val parsed = if (_state.value.smartSearch) MetadataQueryParser.parse(query) else null
        _state.value = _state.value.copy(query = query, parsedQuery = parsed)
        recompute()
    }

    fun setSmartSearch(enabled: Boolean) {
        val parsed = if (enabled) MetadataQueryParser.parse(_state.value.query) else null
        _state.value = _state.value.copy(smartSearch = enabled, parsedQuery = parsed)
        recompute()
    }

    fun setSourceFilter(source: PhotoSource?) {
        _state.value = _state.value.copy(sourceFilter = source)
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
                lastTrashIds = outcome.entryIds,
                message = if (outcome.moved > 0) {
                    "به سبد بازیافت منتقل شد."
                } else {
                    "انتقال به سبد ممکن نشد."
                }
            )
            if (outcome.moved > 0) load()
        }
    }

    fun undoTrash() {
        val ids = _state.value.lastTrashIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { trashManager.restore(ids) }
            _state.value = _state.value.copy(
                lastTrashIds = emptyList(),
                message = if (result.restored > 0) "بازگردانی شد." else "بازگردانی ممکن نشد."
            )
            load()
        }
    }

    fun togglePin(path: String) {
        viewModelScope.launch {
            val pinned = withContext(Dispatchers.IO) { settings.togglePinnedPath(path) }
            val current = _state.value.pinnedPaths
            _state.value = _state.value.copy(
                pinnedPaths = if (pinned) current + path else current - path,
                message = if (pinned) "فایل نگه داشته شد." else "نشانهٔ نگه‌داشتن برداشته شد."
            )
        }
    }

    fun toggleSelect(id: Long) {
        val current = _state.value.selectedIds
        _state.value = _state.value.copy(
            selectedIds = if (id in current) current - id else current + id
        )
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedIds = emptySet())
    }

    fun zipSelected() {
        val files = _state.value.selectedFiles
        if (files.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(message = "در حال ساخت zip…")
            val destination = withContext(Dispatchers.IO) {
                val dir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                )
                File(dir, FileActions.zipName(files.map { File(it.path) }))
            }
            val ok = withContext(Dispatchers.IO) {
                FileActions.zip(files.map { File(it.path) }, destination)
            }
            _state.value = _state.value.copy(
                selectedIds = emptySet(),
                message = if (ok) {
                    "zip ساخته شد: ${destination.absolutePath}"
                } else {
                    "ساخت zip ممکن نشد."
                }
            )
        }
    }

    fun shareSelected() {
        val files = _state.value.selectedFiles
        if (files.isEmpty()) return
        val mime = files.map { it.mimeType }.distinct().singleOrNull() ?: "*/*"
        val intent = FileActions.shareManyIntent(
            getApplication(),
            files.map { File(it.path) },
            mime
        )
        if (intent == null) {
            _state.value = _state.value.copy(message = "اشتراک‌گذاری ممکن نشد.")
            return
        }
        runCatching {
            getApplication<Application>().startActivity(
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        _state.value = _state.value.copy(selectedIds = emptySet())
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
        val sourceFiltered = current.sourceFilter?.let { source ->
            val paths = current.sourcePaths[source.name] ?: emptySet()
            current.all.filter { it.path in paths }
        } ?: current.all
        val smartFiltered = if (current.smartSearch) {
            current.parsedQuery?.let { query ->
                MetadataFilter.apply(sourceFiltered, query, current.duplicatePaths)
            } ?: sourceFiltered
        } else {
            sourceFiltered
        }
        val nameQuery = if (current.smartSearch) "" else current.query
        val visible = FileBrowser.visible(smartFiltered, current.kind, nameQuery, current.folder)
        _state.value = current.copy(display = FileBrowser.sorted(visible, current.sort))
    }
}
