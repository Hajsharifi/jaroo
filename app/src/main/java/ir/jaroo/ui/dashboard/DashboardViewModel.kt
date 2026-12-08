package ir.jaroo.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.ScanProgressBus
import ir.jaroo.scan.metadata.AndroidStorageStatsProvider
import ir.jaroo.service.ScanService
import ir.jaroo.storage.StorageForecastCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }
    private val emptyFolderRepo by lazy { EmptyFolderRepository(db) }
    private val statsProvider = AndroidStorageStatsProvider()

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    /** Set when a scan just reached 100%, so refresh() runs once per completion. */
    private var completionFetched = false

    init {
        viewModelScope.launch {
            ScanProgressBus.progress.collect { progress ->
                if (progress == null) return@collect
                val finished = !progress.paused && progress.overallPercent >= 100f
                _state.value = _state.value.copy(
                    progress = progress,
                    scanning = !progress.paused && progress.overallPercent < 100f
                )
                if (finished && !completionFetched) {
                    completionFetched = true
                    refresh()
                } else if (!finished) {
                    completionFetched = false
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val storage = withContext(Dispatchers.IO) { statsProvider.read() }
            val latest = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val sessions = withContext(Dispatchers.IO) { scanRepo.getAllSessions().first() }
            val freed = withContext(Dispatchers.IO) { trashRepo.sumPurgedSize() }
            val pending = withContext(Dispatchers.IO) { trashRepo.sumActiveSize() }

            val categories = if (latest == null) {
                emptyList()
            } else {
                val stats = withContext(Dispatchers.IO) {
                    fileRepo.getTagStatsForSession(latest.id)
                }
                val emptyFolderCount = withContext(Dispatchers.IO) {
                    emptyFolderRepo.countBySession(latest.id)
                }
                DashboardCategories.build(
                    stats = stats.associate { it.tagName to it },
                    emptyFolderCount = emptyFolderCount
                )
            }

            val forecast = StorageForecastCalculator.forecast(
                points = sessions.map { it.startedAt to it.bytesScanned },
                totalBytes = storage.totalBytes,
                nowMs = System.currentTimeMillis()
            )

            val previous = _state.value
            _state.value = DashboardStateBuilder.build(
                storage = storage,
                freedBytes = freed,
                trashBytes = pending,
                categories = categories,
                hasCompletedScan = latest?.isCompleted == true,
                scanning = previous.progress
                    ?.let { !it.paused && it.overallPercent < 100f }
                    ?: (latest != null && !latest.isCompleted && !latest.isCancelled)
            ).copy(
                progress = previous.progress,
                trend = StorageTrend.build(sessions),
                forecast = forecast
            )
        }
    }

    fun startScan() {
        ScanService.start(getApplication())
        _state.value = _state.value.copy(scanning = true)
    }
}