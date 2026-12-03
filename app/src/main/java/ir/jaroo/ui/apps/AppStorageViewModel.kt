package ir.jaroo.ui.apps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.scan.metadata.AppStorageDiagnostics
import ir.jaroo.scan.metadata.AppStorageStatsProvider
import ir.jaroo.util.AppStorageEntry
import ir.jaroo.util.AppStorageRanking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppStorageUiState(
    val loading: Boolean = true,
    val entries: List<AppStorageEntry> = emptyList(),
    val permissionGranted: Boolean = true,
    val appOpAllowed: Boolean = false,
    val failures: Int = 0,
    val diagnostics: AppStorageDiagnostics? = null,
    val message: String? = null
) {
    val totalBytes: Long
        get() = AppStorageRanking.total(entries)
}

class AppStorageViewModel(application: Application) : AndroidViewModel(application) {

    private val provider = AppStorageStatsProvider(application)

    private val _state = MutableStateFlow(AppStorageUiState())
    val state: StateFlow<AppStorageUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val result = withContext(Dispatchers.IO) { provider.read() }
            val diagnostics = result.diagnostics
            _state.value = AppStorageUiState(
                loading = false,
                entries = AppStorageRanking.rank(result.entries),
                permissionGranted = result.permissionGranted,
                appOpAllowed = diagnostics.appOpMode == android.app.AppOpsManager.MODE_ALLOWED,
                failures = diagnostics.failureCount,
                diagnostics = diagnostics,
                message = when {
                    !result.permissionGranted ->
                        "برای دیدن سهم اپ‌ها، دسترسی «آمار مصرف» را در تنظیمات اندروید بده."
                    result.entries.isEmpty() && diagnostics.appOpMode ==
                        android.app.AppOpsManager.MODE_ALLOWED ->
                        "دسترسی داده شده، ولی اندروید اطلاعات حافظه را برنگرداند. " +
                            "گزارش عیب‌یابی را ببین."
                    result.entries.isEmpty() ->
                        "اطلاعات حافظهٔ اپ‌ها در دسترس نیست."
                    else -> null
                }
            )
        }
    }
}
