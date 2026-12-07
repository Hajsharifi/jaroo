package ir.jaroo.ui.batchrename

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.util.BatchRename
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class BatchRenameUiState(
    val loading: Boolean = true,
    val files: List<ScannedFile> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val prefix: String = "جارو",
    val busy: Boolean = false,
    val message: String? = null
) {
    val selectedFiles: List<ScannedFile>
        get() = files.filter { it.id in selected }
}

class BatchRenameViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }

    private val _state = MutableStateFlow(BatchRenameUiState())
    val state: StateFlow<BatchRenameUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val photos = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getPhotosBySession(it.id) }
            }.orEmpty()
            _state.value = _state.value.copy(loading = false, files = photos)
        }
    }

    fun setPrefix(value: String) {
        _state.value = _state.value.copy(prefix = value)
    }

    fun toggle(id: Long) {
        val next = _state.value.selected.toMutableSet()
        if (!next.add(id)) next.remove(id)
        _state.value = _state.value.copy(selected = next)
    }

    fun toggleAll() {
        val all = _state.value.files.map { it.id }.toSet()
        _state.value = _state.value.copy(
            selected = if (_state.value.selected.size == all.size) emptySet() else all
        )
    }

    fun apply() {
        val snapshot = _state.value
        if (snapshot.busy || snapshot.selected.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val targets = snapshot.selectedFiles
            val prefix = snapshot.prefix.trim()
            val result = withContext(Dispatchers.IO) {
                val plan = BatchRename.plan(
                    targets.map { it.path to it.name },
                    prefix
                )
                var renamed = 0
                var failed = 0
                for ((path, newName) in plan) {
                    val source = File(path)
                    val parent = source.parentFile ?: continue
                    val target = File(parent, newName)
                    if (!source.renameTo(target)) {
                        failed++
                        continue
                    }
                    val file = targets.firstOrNull { it.path == path } ?: continue
                    runCatching {
                        fileRepo.updateFile(
                            file.copy(path = target.absolutePath, name = newName)
                        )
                    }
                    renamed++
                }
                renamed to failed
            }
            val (renamed, failed) = result
            _state.value = _state.value.copy(
                busy = false,
                selected = emptySet(),
                message = buildString {
                    append("$renamed فایل تغییر نام یافت.")
                    if (failed > 0) append(" $failed فایل تغییر نکرد.")
                }
            )
            load()
        }
    }
}
