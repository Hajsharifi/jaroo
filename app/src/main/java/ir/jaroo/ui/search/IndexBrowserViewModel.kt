package ir.jaroo.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.dao.SemanticDao
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class IndexBrowserState(
    val items: List<SemanticDao.IndexItem> = emptyList(),
    val counts: List<SemanticDao.KindCount> = emptyList(),
    val filter: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false
) {
    val visible: List<SemanticDao.IndexItem>
        get() = filter?.let { kind -> items.filter { it.kind == kind } } ?: items

    val total: Int
        get() = totalCount

    fun countOf(kind: String): Int = counts.firstOrNull { it.kind == kind }?.count ?: 0
}

class IndexBrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val semanticDao by lazy { db.semanticDao() }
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

    private val _state = MutableStateFlow(IndexBrowserState())

    private companion object {
        const val PAGE_SIZE = 200
    }
    val state: StateFlow<IndexBrowserState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { semanticDao.summaryPage(PAGE_SIZE, 0) }
            val counts = withContext(Dispatchers.IO) { semanticDao.countsByKind() }
            val total = withContext(Dispatchers.IO) { semanticDao.count() }
            _state.value = _state.value.copy(
                items = items,
                counts = counts,
                totalCount = total,
                hasMore = items.size < total,
                loadingMore = false
            )
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loadingMore || !current.hasMore) return
        _state.value = current.copy(loadingMore = true)
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) {
                semanticDao.summaryPage(PAGE_SIZE, current.items.size)
            }
            val merged = current.items + next
            _state.value = _state.value.copy(
                items = merged,
                hasMore = merged.size < current.totalCount,
                loadingMore = false
            )
        }
    }

    fun setFilter(kind: String?) {
        _state.value = _state.value.copy(filter = kind)
    }

    /** Drops only the vector; the file stays exactly where it was. */
    fun removeFromIndex(item: SemanticDao.IndexItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { semanticDao.deleteByPath(item.path) }
            _state.value = _state.value.copy(
                message = "«${item.name}» از ایندکس حذف شد؛ فایل روی گوشی ماند."
            )
            refresh()
        }
    }

    fun moveToTrash(item: SemanticDao.IndexItem) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val file = withContext(Dispatchers.IO) {
                val latest = scanRepo.getLatestSession()
                latest?.let { fileRepo.getFileByPathAndSession(item.path, it.id) }
            }
            if (file == null) {
                _state.value = _state.value.copy(
                    busy = false,
                    message = "این فایل دیگر در فهرست اسکن نیست."
                )
                return@launch
            }
            val outcome = withContext(Dispatchers.IO) {
                trashManager.moveToTrash(listOf(file))
            }
            if (outcome.moved > 0) {
                withContext(Dispatchers.IO) { semanticDao.deleteByPath(item.path) }
                _state.value = _state.value.copy(
                    busy = false,
                    message = "به سبد بازیافت منتقل شد."
                )
                refresh()
            } else {
                _state.value = _state.value.copy(
                    busy = false,
                    message = "انتقال به سبد ممکن نشد."
                )
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
