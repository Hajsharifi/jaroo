package ir.jaroo.ui.search

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.search.IndexProgress
import ir.jaroo.search.IndexState
import ir.jaroo.search.RankedResult
import ir.jaroo.search.SearchKind
import ir.jaroo.search.SearchRanker
import ir.jaroo.search.SemanticIndexer
import ir.jaroo.search.VectorCache
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import ir.jaroo.util.ImageUtil
import ir.jaroo.util.SearchHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SearchUiState(
    val modelInstalled: Boolean = false,
    val modelLoaded: Boolean = false,
    val indexedCount: Int = 0,
    val index: IndexProgress = IndexProgress(),
    val query: String = "",
    val kind: SearchKind = SearchKind.PHOTO,
    val results: List<RankedResult> = emptyList(),
    val searching: Boolean = false,
    val searchingImage: Boolean = false,
    val busy: Boolean = false,
    val batchSize: Int = 200,
    val dimension: Int = 256,
    val history: List<String> = emptyList(),
    val savedSearches: List<String> = emptyList(),
    val lastTrashIds: List<Long> = emptyList(),
    val message: String? = null
) {
    val indexing: Boolean
        get() = index.state == IndexState.RUNNING || index.state == IndexState.LOADING

    val indexReady: Boolean
        get() = indexedCount > 0
}

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }
    private val settings by lazy { SettingsRepository(application) }
    private val semanticDao by lazy { db.semanticDao() }

    private val embedding = EmbeddingProvider.engine
    private val indexer by lazy {
        SemanticIndexer(fileRepo, scanRepo, semanticDao, embedding)
    }

    private val trashManager by lazy {
        TrashManager(
            trashRoot = TrashManager.rootFor(getApplication()),
            repository = trashRepo,
            notifier = AndroidMediaStoreNotifier(getApplication())
        )
    }

    private var indexJob: Job? = null
    private var lastQueryVector: FloatArray? = null
    private val vectorCache = VectorCache()

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val info = ModelCatalog.defaultEmbedding
            val installed = modelFile(info).let { it.isFile && it.length() > 0 }
            val count = withContext(Dispatchers.IO) { semanticDao.countByKind("PHOTO") }
            val dimension = runCatching { settings.indexDimension.first() }.getOrDefault(256)
            val history = runCatching { settings.searchHistory.first() }.getOrDefault(emptyList())
            val saved = runCatching { settings.savedSearches.first() }.getOrDefault(emptyList())
            embedding.setOutputSize(dimension)
            _state.update {
                it.copy(
                    modelInstalled = installed,
                    modelLoaded = embedding.isLoaded,
                    indexedCount = count,
                    dimension = dimension,
                    history = history,
                    savedSearches = saved
                )
            }
        }
    }

    fun startIndexing() {
        if (indexJob?.isActive == true) return
        val info = ModelCatalog.defaultEmbedding
        if (!modelFile(info).isFile) {
            _state.update {
                it.copy(message = "اول مدل جست‌وجو را از تب «مدل‌ها» دانلود کن.")
            }
            return
        }

        val limit = if (_state.value.batchSize <= 0) Int.MAX_VALUE else _state.value.batchSize
        indexJob = viewModelScope.launch {
            var cancelled = false
            try {
                _state.update {
                    it.copy(
                        busy = true,
                        message = null,
                        index = IndexProgress(state = IndexState.LOADING)
                    )
                }

                // The chat model has to go: both together do not fit in memory.
                val chatWasLoaded = EngineProvider.engine.isLoaded
                embedding.setOutputSize(_state.value.dimension)
                val loaded = EmbeddingProvider.ensureLoaded(modelFile(info).absolutePath)
                if (!loaded) {
                    _state.update {
                        it.copy(
                            busy = false,
                            index = IndexProgress(state = IndexState.ERROR),
                            message = "مدل جست‌وجو بالا نیامد — ${embedding.lastError ?: "دلیل نامشخص"}"
                        )
                    }
                    return@launch
                }

                if (chatWasLoaded) {
                    _state.update {
                        it.copy(message = "برای آزادسازی حافظه، مدل چت بسته شد؛ با برگشت به چت دوباره بار می‌شود.")
                    }
                }

                vectorCache.invalidate()
                _state.update { it.copy(index = IndexProgress(state = IndexState.RUNNING)) }

                val summary = indexer.run(
                    modelId = info.id,
                    dimension = _state.value.dimension,
                    limit = limit,
                    onProgress = { progress ->
                        _state.update { it.copy(index = progress) }
                    }
                )

                vectorCache.invalidate()
                val count = withContext(Dispatchers.IO) { semanticDao.countByKind("PHOTO") }
                _state.update {
                    it.copy(
                        busy = false,
                        indexedCount = count,
                        modelLoaded = embedding.isLoaded,
                        message = when {
                            summary.cancelled -> "ایندکس متوقف شد؛ هر وقت خواستی ادامه بده."
                            summary.lastError != null && summary.added == 0 -> summary.lastError
                            summary.remaining > 0 ->
                                "${summary.added} مورد ایندکس شد؛ ${summary.remaining} مورد دیگر مانده."
                            else -> "ایندکس آماده است."
                        }
                    )
                }
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            } finally {
                if (cancelled) {
                    // Reading the count must survive the cancelled context.
                    val count = withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { semanticDao.countByKind("PHOTO") }
                            .getOrDefault(_state.value.indexedCount)
                    }
                    _state.update {
                        it.copy(
                            busy = false,
                            indexedCount = count,
                            modelLoaded = embedding.isLoaded,
                            index = it.index.copy(state = IndexState.PAUSED),
                            message = "ایندکس متوقف شد؛ هر وقت خواستی ادامه بده."
                        )
                    }
                }
            }
        }
    }
    fun setBatchSize(size: Int) {
        _state.update { it.copy(batchSize = size) }
    }

    fun stopIndexing() {
        indexJob?.cancel()
        _state.update { it.copy(index = it.index.copy(state = IndexState.PAUSED)) }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun submit() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return
        if (_state.value.indexedCount == 0) {
            _state.update { it.copy(message = "اول ایندکس را بساز؛ بعد می‌توانی جست‌وجو کنی.") }
            return
        }

        val history = SearchHistory.add(_state.value.history, query)
        _state.update { it.copy(history = history) }
        viewModelScope.launch { runCatching { settings.setSearchHistory(history) } }

        viewModelScope.launch {
            _state.update { it.copy(searching = true, message = null) }
            val info = ModelCatalog.defaultEmbedding
            embedding.setOutputSize(_state.value.dimension)
            if (!EmbeddingProvider.ensureLoaded(modelFile(info).absolutePath)) {
                _state.update {
                    it.copy(
                        searching = false,
                        message = "مدل جست‌وجو بارگذاری نشد — ${embedding.lastError ?: "دلیل نامشخص"}"
                    )
                }
                return@launch
            }

            val vector = embedding.embedText(query)
            if (vector == null) {
                _state.update {
                    it.copy(
                        searching = false,
                        message = "پرسشت به بردار تبدیل نشد — ${embedding.lastError ?: "دلیل نامشخص"}"
                    )
                }
                return@launch
            }

            lastQueryVector = vector
            val results = withContext(Dispatchers.IO) {
                val decoded = vectorCache.get(semanticDao.all())
                SearchRanker.rankDecoded(vector, decoded, _state.value.kind)
            }
            _state.update { it.copy(searching = false, results = results, modelLoaded = true) }
        }
    }

    fun searchByImageUri(uri: Uri) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                ImageUtil.fromUri(getApplication(), uri)
            }
            if (bytes == null) {
                _state.update { it.copy(message = "این عکس خوانده نشد؛ عکس دیگری انتخاب کن.") }
            } else {
                searchByImage(bytes)
            }
        }
    }

    /** Finds indexed photos that look like the picked image. */
    fun searchByImage(bytes: ByteArray) {
        if (_state.value.indexedCount == 0) {
            _state.update { it.copy(message = "اول ایندکس عکس‌ها را بساز؛ بعد می‌توانی با عکس جست‌وجو کنی.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(searchingImage = true, message = null) }
            val info = ModelCatalog.defaultEmbedding
            embedding.setOutputSize(_state.value.dimension)
            if (!EmbeddingProvider.ensureLoaded(modelFile(info).absolutePath)) {
                _state.update {
                    it.copy(
                        searchingImage = false,
                        message = "مدل جست‌وجو بارگذاری نشد — ${embedding.lastError ?: "دلیل نامشخص"}"
                    )
                }
                return@launch
            }
            val vector = embedding.embedImage(bytes)
            if (vector == null) {
                _state.update {
                    it.copy(
                        searchingImage = false,
                        message = "این عکس به بردار تبدیل نشد — ${embedding.lastError ?: "دلیل نامشخص"}"
                    )
                }
                return@launch
            }
            lastQueryVector = vector
            val results = withContext(Dispatchers.IO) {
                val decoded = vectorCache.get(semanticDao.all())
                SearchRanker.rankDecoded(vector, decoded, SearchKind.PHOTO)
            }
            _state.update {
                it.copy(
                    searchingImage = false,
                    results = results,
                    modelLoaded = true,
                    message = if (results.isEmpty()) "عکس مشابهی در ایندکس پیدا نشد." else null
                )
            }
        }
    }

    fun useHistory(query: String) {
        _state.update { it.copy(query = query) }
        submit()
    }

    fun clearHistory() {
        _state.update { it.copy(history = emptyList()) }
        viewModelScope.launch { runCatching { settings.setSearchHistory(emptyList()) } }
    }

    /** Pins the current query as a saved search. */
    fun saveCurrentSearch() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return
        val saved = SearchHistory.add(_state.value.savedSearches, query, max = 20)
        _state.update { it.copy(savedSearches = saved) }
        viewModelScope.launch { runCatching { settings.setSavedSearches(saved) } }
    }

    fun removeSavedSearch(query: String) {
        val saved = SearchHistory.remove(_state.value.savedSearches, query)
        _state.update { it.copy(savedSearches = saved) }
        viewModelScope.launch { runCatching { settings.setSavedSearches(saved) } }
    }

    fun undoTrash() {
        val ids = _state.value.lastTrashIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { trashManager.restore(ids) }
            val count = withContext(Dispatchers.IO) { semanticDao.countByKind("PHOTO") }
            _state.update {
                it.copy(
                    lastTrashIds = emptyList(),
                    indexedCount = count,
                    message = if (result.restored > 0) {
                        "بازگردانی شد."
                    } else {
                        "بازگردانی ممکن نشد."
                    }
                )
            }
            refresh()
        }
    }

    fun setKind(kind: SearchKind) {
        val vector = lastQueryVector
        _state.update { it.copy(kind = kind) }
        if (vector == null) return
        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                val decoded = vectorCache.get(semanticDao.all())
                SearchRanker.rankDecoded(vector, decoded, kind)
            }
            _state.update { it.copy(results = results) }
        }
    }

    fun moveToTrash(result: RankedResult) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                // Vectors remember the id from the scan that indexed them. After a
                // rescan those ids are gone, so resolve by path in the latest one.
                val latest = scanRepo.getLatestSession()
                latest?.let { fileRepo.getFileByPathAndSession(result.item.path, it.id) }
                    ?: fileRepo.getFileById(result.item.fileId)
            }
            if (file == null) {
                _state.update { it.copy(message = "این فایل دیگر در فهرست اسکن نیست.") }
                return@launch
            }
            val outcome = withContext(Dispatchers.IO) {
                trashManager.moveToTrash(listOf(file))
            }
            if (outcome.moved > 0) {
                withContext(Dispatchers.IO) { semanticDao.deleteByPath(result.item.path) }
                vectorCache.invalidate()
                val remaining = _state.value.results.filterNot { it.item.path == result.item.path }
                val count = withContext(Dispatchers.IO) { semanticDao.countByKind("PHOTO") }
                _state.update {
                    it.copy(
                        results = remaining,
                        indexedCount = count,
                        lastTrashIds = outcome.entryIds,
                        message = "به سبد بازیافت منتقل شد."
                    )
                }
            } else {
                _state.update { it.copy(message = "انتقال به سبد ممکن نشد.") }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearIndex() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { semanticDao.clear() }
            vectorCache.invalidate()
            lastQueryVector = null
            _state.update {
                it.copy(indexedCount = 0, results = emptyList(), index = IndexProgress())
            }
        }
    }

    override fun onCleared() {
        indexJob?.cancel()
        super.onCleared()
    }

    private fun modelFile(info: ir.jaroo.ai.ModelInfo): File =
        File(getApplication<Application>().filesDir, "models/${info.effectiveFileName}")

}
