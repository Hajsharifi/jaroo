package ir.jaroo.ui.trash

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.TrashEntry
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.DuplicateReconciler
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import ir.jaroo.widget.StorageWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrashUiState(
    val entries: List<TrashEntry> = emptyList(),
    val totalBytes: Long = 0,
    val busy: Boolean = false,
    val message: String? = null,
    val showEmptyConfirmation: Boolean = false
)

class TrashViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val repository by lazy { TrashRepository(db) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val reconciler by lazy { DuplicateReconciler(fileRepo, scanRepo) }

    private val trashManager: TrashManager by lazy {
        TrashManager(
            trashRoot = TrashManager.rootFor(application),
            repository = repository,
            notifier = AndroidMediaStoreNotifier(application)
        )
    }

    private val _state = MutableStateFlow(TrashUiState())
    val state: StateFlow<TrashUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { repository.getActiveEntriesSync() }
            _state.value = _state.value.copy(
                entries = entries,
                totalBytes = entries.sumOf { it.sizeBytes }
            )
        }
    }

    fun restore(id: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = withContext(Dispatchers.IO) { trashManager.restore(listOf(id)) }
            if (result.restored > 0) {
                withContext(Dispatchers.IO) {
                    scanRepo.getLatestSession()?.let { reconciler.reconcile(it.id) }
                }
            }
            _state.value = _state.value.copy(
                busy = false,
                message = if (result.restored > 0) "فایل بازگردانده شد" else "بازگردانی ناموفق بود"
            )
            refresh()
        }
    }

    fun requestEmpty() {
        _state.value = _state.value.copy(showEmptyConfirmation = true)
    }

    fun dismissEmptyConfirmation() {
        _state.value = _state.value.copy(showEmptyConfirmation = false)
    }

    fun confirmEmpty() {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, showEmptyConfirmation = false)
            val result = withContext(Dispatchers.IO) { trashManager.empty() }
            StorageWidgetProvider.updateAll(getApplication<Application>())
            _state.value = _state.value.copy(
                busy = false,
                message = "${result.purged} فایل پاک شد"
            )
            refresh()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}