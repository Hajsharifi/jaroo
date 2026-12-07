package ir.jaroo.ui.archive

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.documents.ZipEntryInfo
import ir.jaroo.documents.ZipInspector
import ir.jaroo.storage.ZipExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ArchiveState(
    val fileName: String? = null,
    val loading: Boolean = false,
    val entries: List<ZipEntryInfo> = emptyList(),
    val duplicateGroups: Int = 0,
    val totalBytes: Long = 0,
    val message: String? = null,
    val extracting: Boolean = false
) {
    val isEmpty: Boolean get() = entries.isEmpty()
}

/** Browses a zip the user picked and extracts it safely. Nothing is deleted. */
class ArchiveViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ArchiveState())
    val state: StateFlow<ArchiveState> = _state.asStateFlow()

    /** Reads the archive the user picked. The copy lives in the cache. */
    fun open(uri: Uri) {
        viewModelScope.launch {
            _state.value = ArchiveState(loading = true)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val cacheFile = File(getApplication<Application>().cacheDir, "archive-preview.zip")
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.use { input -> cacheFile.outputStream().use { input.copyTo(it) } }
                        ?: return@runCatching null
                    cacheFile
                }.getOrNull()
            }
            if (result == null) {
                _state.value = ArchiveState(message = "این فایل خوانده نشد.")
                return@launch
            }
            load(result)
        }
    }

    fun reload() {
        val cached = File(getApplication<Application>().cacheDir, "archive-preview.zip")
        if (cached.isFile) load(cached)
    }

    private fun load(file: File) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val entries = withContext(Dispatchers.IO) { ZipInspector.entries(file.absolutePath) }
            val duplicates = ZipInspector.duplicates(entries)
            _state.value = ArchiveState(
                fileName = file.name,
                loading = false,
                entries = entries,
                duplicateGroups = duplicates.size,
                totalBytes = entries.sumOf { it.size },
                message = if (entries.isEmpty()) "آرشیو خالی است یا خوانده نشد." else null
            )
        }
    }

    /** Extracts into the public Downloads/Jaroo folder; never overwrites blindly. */
    fun extract() {
        val cached = File(getApplication<Application>().cacheDir, "archive-preview.zip")
        if (!cached.isFile) return
        viewModelScope.launch {
            _state.value = _state.value.copy(extracting = true, message = null)
            val destination = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Jaroo"
            )
            val result = withContext(Dispatchers.IO) {
                runCatching { ZipExtractor.extract(cached, destination) }.getOrNull()
            }
            _state.value = _state.value.copy(
                extracting = false,
                message = when {
                    result == null -> "استخراج ناموفق بود."
                    result.failed > 0 ->
                        "${result.extracted} فایل استخراج شد؛ ${result.failed} فایل ممکن نبود."
                    else -> "در Downloads/Jaroo استخراج شد (${result.extracted} فایل)."
                }
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
