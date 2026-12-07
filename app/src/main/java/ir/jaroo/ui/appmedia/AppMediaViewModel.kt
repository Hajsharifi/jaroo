package ir.jaroo.ui.appmedia

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.scan.metadata.OtherAppMediaScanner
import ir.jaroo.util.AppMediaBreakdown
import ir.jaroo.util.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppMediaRow(
    val packageName: String,
    val perType: Map<MediaType, Long>
) {
    val totalBytes: Long
        get() = AppMediaBreakdown.totalOf(perType)
}

class AppMediaViewModel(application: Application) : AndroidViewModel(application) {

    private val _rows = MutableStateFlow<List<AppMediaRow>>(emptyList())
    val rows: StateFlow<List<AppMediaRow>> = _rows.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            val rows = withContext(Dispatchers.IO) {
                runCatching {
                    val files = OtherAppMediaScanner().scanFiles()
                    AppMediaBreakdown.byPackage(files)
                        .map { (packageName, perType) -> AppMediaRow(packageName, perType) }
                        .sortedByDescending { it.totalBytes }
                }.getOrDefault(emptyList())
            }
            _rows.value = rows
            _loading.value = false
        }
    }
}
