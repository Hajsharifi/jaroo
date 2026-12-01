package ir.jaroo.ui.lab

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.GenStats
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.ai.ModelInfo
import ir.jaroo.ai.ModelStore
import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class BenchmarkResult(
    val modelName: String,
    val ttftMs: Long? = null,
    val tokensPerSecond: Double? = null,
    val tokens: Int = 0,
    val error: String? = null
)

data class LabUiState(
    val prompt: String = "حافظهٔ من را در سه نکتهٔ کوتاه خلاصه کن.",
    val running: Boolean = false,
    val output: String = "",
    val stats: GenStats? = null,
    val error: String? = null,
    val savedPrompts: List<String> = emptyList(),
    val benchmarking: Boolean = false,
    val benchmark: List<BenchmarkResult> = emptyList()
)

class LabViewModel(application: Application) : AndroidViewModel(application) {

    private val settings by lazy { SettingsRepository(application) }
    private val store by lazy { ModelStore(File(application.filesDir, "models"), settings) }
    private val engine = EngineProvider.engine

    private val _state = MutableStateFlow(LabUiState())
    val state: StateFlow<LabUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var loadedModelId: String? = null

    fun onPromptChange(value: String) {
        _state.value = _state.value.copy(prompt = value)
    }

    fun savePrompt() {
        val prompt = _state.value.prompt.trim()
        if (prompt.isEmpty() || prompt in _state.value.savedPrompts) return
        _state.value = _state.value.copy(savedPrompts = listOf(prompt) + _state.value.savedPrompts)
    }

    fun usePrompt(prompt: String) {
        _state.value = _state.value.copy(prompt = prompt)
    }

    private suspend fun ensureModel(): ModelInfo? {
        val info = runCatching { store.activeModel() ?: store.installed().firstOrNull() }.getOrNull()
            ?: return null
        if (engine.isLoaded && loadedModelId == info.id) return info
        val ok = runCatching { EngineProvider.ensureLoaded(store.file(info).absolutePath) }.getOrDefault(false)
        loadedModelId = if (ok) info.id else null
        if (!ok) {
            _state.value = _state.value.copy(
                error = engine.lastError ?: "بارگذاری مدل ناموفق بود."
            )
            return null
        }
        return info
    }

    fun run() {
        if (_state.value.running) return
        val prompt = _state.value.prompt.trim()
        if (prompt.isEmpty()) return
        _state.value = _state.value.copy(running = true, output = "", error = null, stats = null)

        job = viewModelScope.launch {
            try {
                val info = ensureModel()
                if (info == null) {
                    _state.value = _state.value.copy(running = false)
                    return@launch
                }
                engine.generate(prompt, GenParams(maxTokens = 512, temperature = 0.6f))
                    .collect { event ->
                        when (event) {
                            is GenEvent.Token -> _state.value = _state.value.copy(
                                output = _state.value.output + event.text
                            )
                            is GenEvent.Done -> _state.value = _state.value.copy(stats = event.stats)
                            is GenEvent.Error -> _state.value = _state.value.copy(error = event.message)
                        }
                    }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(error = t.message ?: "خطای نامشخص")
            } finally {
                _state.value = _state.value.copy(running = false)
            }
        }
    }

    fun stop() {
        engine.cancel()
        job?.cancel()
        _state.value = _state.value.copy(running = false)
    }

    /**
     * Runs the same prompt against every installed model, one after another,
     * so the numbers are comparable on this device.
     */
    fun runBenchmark() {
        if (_state.value.benchmarking) return
        val models = runCatching { store.installed() }.getOrDefault(emptyList())
        if (models.isEmpty()) {
            _state.value = _state.value.copy(
                benchmark = emptyList(),
                error = "هیچ مدلی نصب نیست؛ از تب «مدل‌ها» یکی را دانلود کن."
            )
            return
        }

        _state.value = _state.value.copy(benchmarking = true, benchmark = emptyList(), error = null)
        viewModelScope.launch {
            val results = mutableListOf<BenchmarkResult>()
            val prompt = "در یک جمله بگو امروز چه کاری می‌توانی برای حافظهٔ گوشی انجام دهی."

            for (model in models) {
                val loaded = runCatching { engine.load(store.file(model).absolutePath) }.getOrDefault(false)
                if (!loaded) {
                    results += BenchmarkResult(
                        modelName = model.displayName,
                        error = engine.lastError ?: "بارگذاری ناموفق"
                    )
                    _state.value = _state.value.copy(benchmark = results.toList())
                    continue
                }

                var stats: GenStats? = null
                var failure: String? = null
                val text = StringBuilder()
                engine.generate(prompt, GenParams(maxTokens = 96, temperature = 0.2f))
                    .collect { event ->
                        when (event) {
                            is GenEvent.Token -> text.append(event.text)
                            is GenEvent.Done -> stats = event.stats
                            is GenEvent.Error -> failure = event.message
                        }
                    }

                results += BenchmarkResult(
                    modelName = model.displayName,
                    ttftMs = stats?.ttftMs,
                    tokensPerSecond = stats?.tokensPerSecond,
                    tokens = stats?.tokenCount ?: 0,
                    error = when {
                        failure != null -> failure
                        text.isBlank() -> "پاسخ خالی"
                        else -> null
                    }
                )
                engine.unload()
                loadedModelId = null
                _state.value = _state.value.copy(benchmark = results.toList())
            }

            _state.value = _state.value.copy(benchmarking = false)
        }
    }

    override fun onCleared() {
        engine.unload()
        super.onCleared()
    }
}
