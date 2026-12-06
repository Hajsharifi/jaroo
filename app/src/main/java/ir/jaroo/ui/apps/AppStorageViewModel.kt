package ir.jaroo.ui.apps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.scan.metadata.AppStorageStatsProvider
import ir.jaroo.util.AppStorageStatus
import ir.jaroo.util.UnusedApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppStorageViewModel(application: Application) : AndroidViewModel(application) {

    private val provider = AppStorageStatsProvider(application)

    private val _state = MutableStateFlow(
        AppStorageUi.pending(AppStorageStatus.Access.MISSING, 0, permissionGranted = false)
    )
    val state: StateFlow<AppStorageUiState> = _state.asStateFlow()

    init {
        load()
    }

    /**
     * Reads the sizes of every app.
     *
     * The usage-access state is checked first, because it is cheap and the
     * screen has to show it right away; the size query itself takes a while.
     */
    fun load() {
        viewModelScope.launch {
            val access = withContext(Dispatchers.IO) { provider.checkAccess() }
            val status = AppStorageStatus.access(access.permissionGranted, access.appOpMode)
            _state.value = AppStorageUi.pending(
                access = status,
                appOpMode = access.appOpMode,
                permissionGranted = access.permissionGranted
            )

            val result = withContext(Dispatchers.IO) { provider.read() }
            val diagnostics = result.diagnostics
            val finalStatus = AppStorageStatus.access(
                diagnostics.permissionGranted,
                diagnostics.appOpMode
            )
            val unused = withContext(Dispatchers.IO) {
                val usage = provider.readUsage()
                UnusedApps.select(result.entries, usage, System.currentTimeMillis())
            }
            _state.value = AppStorageUi.loaded(
                access = finalStatus,
                appOpMode = diagnostics.appOpMode,
                entries = result.entries,
                diagnostics = diagnostics,
                unused = unused
            )
        }
    }

    /**
     * Called when the screen comes back into view.
     *
     * The full query only runs again when the permission state changed, for
     * example after the user granted usage access in Android's settings.
     */
    fun onResume() {
        viewModelScope.launch {
            if (_state.value.loading) return@launch
            val access = withContext(Dispatchers.IO) { provider.checkAccess() }
            val status = AppStorageStatus.access(access.permissionGranted, access.appOpMode)
            val current = _state.value
            if (status != current.access || current.entries.isEmpty()) {
                load()
            } else {
                _state.value = current.copy(access = status, appOpMode = access.appOpMode)
            }
        }
    }
}
