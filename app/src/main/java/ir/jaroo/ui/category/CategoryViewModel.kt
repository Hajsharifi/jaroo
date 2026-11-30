package ir.jaroo.ui.category

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.CategoryCatalog
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class CategoryUiState(
    val tag: String = "",
    val title: String = "",
    val files: List<ScannedFile> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val message: String? = null,
    val isWarningCategory: Boolean = false,
    val hint: String? = null
) {
    val selectedBytes: Long
        get() = SelectionCalculator.selectedBytes(selectedIds, files)
}

class CategoryViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }

    private lateinit var trashManager: TrashManager

    private val _state = MutableStateFlow(CategoryUiState())
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    fun init(tag: String) {
        if (_state.value.tag == tag) return

        val trashRoot = File(
            Environment.getExternalStorageDirectory(),
            "Android/media/${getApplication<Application>().packageName}/trash"
        )
        trashManager = TrashManager(
            trashRoot = trashRoot,
            repository = trashRepo,
            notifier = AndroidMediaStoreNotifier(getApplication())
        )

        val info = CategoryCatalog.info(tag)
        _state.value = CategoryUiState(
            tag = tag,
            title = info.title,
            isWarningCategory = info.warning,
            hint = info.fallbackHint
        )
        load()
    }

    fun load() {
        val tag = _state.value.tag
        if (tag.isEmpty()) return
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() } ?: return@launch
            val files = withContext(Dispatchers.IO) {
                SelectionCalculator.dedupeByPath(fileRepo.filesByTag(tag, session.id))
            }
            _state.value = _state.value.copy(
                files = files,
                selectedIds = _state.value.selectedIds.filter { id -> files.any { it.id == id } }.toSet()
            )
        }
    }

    fun toggle(id: Long) {
        _state.value = _state.value.copy(
            selectedIds = SelectionCalculator.toggle(_state.value.selectedIds, id)
        )
    }

    fun toggleAll() {
        val files = _state.value.files
        val all = if (SelectionCalculator.allSelected(_state.value.selectedIds, files)) {
            emptySet()
        } else {
            files.map { it.id }.toSet()
        }
        _state.value = _state.value.copy(selectedIds = all)
    }

    fun moveSelectedToTrash() {
        val selected = _state.value.files.filter { it.id in _state.value.selectedIds }
        if (selected.isEmpty()) return

        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val result = withContext(Dispatchers.IO) { trashManager.moveToTrash(selected) }
            val remaining = _state.value.files.filterNot { it.id in _state.value.selectedIds }
            _state.value = _state.value.copy(
                files = remaining,
                selectedIds = emptySet(),
                busy = false,
                message = "${result.moved} فایل به سبد بازیافت منتقل شد" +
                    if (result.failed > 0) " (${result.failed} ناموفق)" else ""
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}