package ir.jaroo.ui.timeline

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.util.MonthBucket
import ir.jaroo.util.PhotoTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TimelineViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }

    private val _buckets = MutableStateFlow<List<MonthBucket>>(emptyList())
    val buckets: StateFlow<List<MonthBucket>> = _buckets.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val latest = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (latest == null) {
                _buckets.value = emptyList()
                return@launch
            }
            val photos = withContext(Dispatchers.IO) { fileRepo.getPhotosBySession(latest.id) }
            _buckets.value = PhotoTimeline.build(photos)
        }
    }
}
