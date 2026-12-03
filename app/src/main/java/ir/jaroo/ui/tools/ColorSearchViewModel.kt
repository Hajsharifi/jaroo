package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.photo.DominantColors
import ir.jaroo.search.ColorSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ColorSearchUiState(
    val loading: Boolean = true,
    val palette: List<Int> = defaultPalette,
    val selected: Int? = null,
    val results: List<ScannedFile> = emptyList(),
    val message: String? = null
)

private val defaultPalette = listOf(
    0xFFE53935.toInt(), 0xFFFB8C00.toInt(), 0xFFFDD835.toInt(), 0xFF7CB342.toInt(),
    0xFF00897B.toInt(), 0xFF1E88E5.toInt(), 0xFF3949AB.toInt(), 0xFF8E24AA.toInt(),
    0xFFD81B60.toInt(), 0xFF6D4C41.toInt(), 0xFF757575.toInt(), 0xFF212121.toInt(),
    0xFFF5F5F5.toInt(), 0xFF90CAF9.toInt(), 0xFFA5D6A7.toInt(), 0xFFFFCCBC.toInt()
)

class ColorSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val metadataDao by lazy { db.photoMetadataDao() }

    private var filesByPath: Map<String, ScannedFile> = emptyMap()
    private var colorsByPath: Map<String, List<Int>> = emptyMap()

    private val _state = MutableStateFlow(ColorSearchUiState())
    val state: StateFlow<ColorSearchUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session == null) {
                _state.value = ColorSearchUiState(loading = false, message = "اول یک اسکن انجام بده.")
                return@launch
            }
            val files = withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(session.id) }
            val metadata = withContext(Dispatchers.IO) { metadataDao.all() }
            filesByPath = files.associateBy { it.path }
            colorsByPath = metadata
                .filter { !it.dominantColors.isNullOrBlank() }
                .associate { it.path to DominantColors.decode(it.dominantColors) }
            _state.value = _state.value.copy(
                loading = false,
                message = if (colorsByPath.isEmpty()) {
                    "اول «تحلیل عکس‌ها» را در همین صفحه اجرا کن."
                } else {
                    null
                }
            )
        }
    }

    fun select(color: Int) {
        val ranked = ColorSearch.rank(color, colorsByPath.toList())
        val results = ranked.mapNotNull { (path, _) -> filesByPath[path] }
        _state.value = _state.value.copy(
            selected = color,
            results = results,
            message = if (results.isEmpty()) "عکسی با این رنگ پیدا نشد." else null
        )
    }
}
