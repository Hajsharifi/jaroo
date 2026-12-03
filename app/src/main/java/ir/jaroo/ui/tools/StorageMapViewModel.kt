package ir.jaroo.ui.tools

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.storage.StorageMapData
import ir.jaroo.storage.TreemapItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StorageMapUiState(
    val loading: Boolean = true,
    val items: List<TreemapItem> = emptyList(),
    val totalBytes: Long = 0,
    val message: String? = null
)

class StorageMapViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }

    private val _state = MutableStateFlow(StorageMapUiState())
    val state: StateFlow<StorageMapUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session == null) {
                _state.value = StorageMapUiState(
                    loading = false,
                    message = "اول یک اسکن انجام بده."
                )
                return@launch
            }
            val files = withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(session.id) }
            val root = Environment.getExternalStorageDirectory().absolutePath
            val items = withContext(Dispatchers.Default) { StorageMapData.topFolders(files, root) }
            _state.value = StorageMapUiState(
                loading = false,
                items = items,
                totalBytes = items.sumOf { it.sizeBytes },
                message = if (items.isEmpty()) "فایلی برای نمایش نیست." else null
            )
        }
    }
}
