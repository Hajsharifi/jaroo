package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.search.City
import ir.jaroo.search.IranCities
import ir.jaroo.search.LocationSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CityCount(val city: City, val count: Int)

data class LocationSearchUiState(
    val loading: Boolean = true,
    val cities: List<CityCount> = emptyList(),
    val selected: City? = null,
    val results: List<ScannedFile> = emptyList(),
    val message: String? = null
)

class LocationSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val metadataDao by lazy { db.photoMetadataDao() }

    private var filesByPath: Map<String, ScannedFile> = emptyMap()
    private var points: List<Triple<String, Double, Double>> = emptyList()

    private val _state = MutableStateFlow(LocationSearchUiState())
    val state: StateFlow<LocationSearchUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session == null) {
                _state.value = LocationSearchUiState(loading = false, message = "اول یک اسکن انجام بده.")
                return@launch
            }
            val files = withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(session.id) }
            val metadata = withContext(Dispatchers.IO) { metadataDao.all() }
            filesByPath = files.associateBy { it.path }
            points = metadata.mapNotNull { meta ->
                val lat = meta.latitude ?: return@mapNotNull null
                val lon = meta.longitude ?: return@mapNotNull null
                Triple(meta.path, lat, lon)
            }
            val counts = points.mapNotNull { (_, lat, lon) ->
                LocationSearch.nearestCity(lat, lon, IranCities.all)
            }.groupingBy { it }.eachCount()
                .map { (city, count) -> CityCount(city, count) }
                .sortedByDescending { it.count }
            _state.value = _state.value.copy(
                loading = false,
                cities = counts,
                message = if (points.isEmpty()) {
                    "عکسی با موقعیت مکانی پیدا نشد. «تحلیل عکس‌ها» را اجرا کن."
                } else {
                    null
                }
            )
        }
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selected = null, results = emptyList())
    }

    fun select(city: City) {
        val paths = LocationSearch.withinRadius(city.latitude, city.longitude, 60.0, points)
        val results = paths.mapNotNull { filesByPath[it] }
        _state.value = _state.value.copy(
            selected = city,
            results = results,
            message = if (results.isEmpty()) "عکسی در این شهر پیدا نشد." else null
        )
    }
}
