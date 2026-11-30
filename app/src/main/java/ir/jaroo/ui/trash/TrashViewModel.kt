package ir.jaroo.ui.trash

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.TrashEntry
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
import java.io.File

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

    private val trashManager: TrashManager by lazy {
        TrashManager(
            trashRoot = File(
                Environment.getExternalStorageDirectory(),
                "Android/media/${application.packageName}/trash"
            ),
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