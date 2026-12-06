package ir.jaroo.ui.cleanup

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.ui.dashboard.DashboardCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CleanupGuideViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val emptyFolderRepo by lazy { EmptyFolderRepository(db) }

    private val _steps = MutableStateFlow<List<CleanupStep>>(emptyList())
    val steps: StateFlow<List<CleanupStep>> = _steps.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (latest == null) {
                _steps.value = emptyList()
                return@launch
            }
            val stats = withContext(Dispatchers.IO) { fileRepo.getTagStatsForSession(latest.id) }
            val emptyCount = withContext(Dispatchers.IO) {
                emptyFolderRepo.countBySession(latest.id)
            }
            val categories = DashboardCategories.build(
                stats = stats.associate { it.tagName to it },
                emptyFolderCount = emptyCount
            )
            _steps.value = CleanupGuide.steps(categories)
        }
    }
}
