package ir.jaroo.ui.tools

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.ModelStore
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.photo.OcrImagePreprocessor
import ir.jaroo.photo.OcrLanguage
import ir.jaroo.photo.OcrPromptBuilder
import ir.jaroo.util.ImageUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class OcrUiState(
    val imageBytes: ByteArray? = null,
    val imageName: String? = null,
    val running: Boolean = false,
    val result: String = "",
    val message: String? = null,
    val language: OcrLanguage = OcrLanguage.AUTO,
    val highAccuracy: Boolean = false,
    val progress: String? = null,
    val modelName: String? = null
)

/**
 * OCR through the local vision model. It is not a bounding-box OCR engine, but
 * the pipeline now uses a larger image, grayscale/contrast preprocessing,
 * optional 2×2 tiling and a bilingual prompt, which fixes the worst failures
 * on small English and Persian text.
 */
class OcrViewModel(application: Application) : AndroidViewModel(application) {

    private val settings by lazy { SettingsRepository(application) }
    private val store by lazy { ModelStore(File(application.filesDir, "models"), settings) }
    private val engine = EngineProvider.engine

    private var job: Job? = null
    private val _state = MutableStateFlow(OcrUiState())
    val state: StateFlow<OcrUiState> = _state.asStateFlow()

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                ImageUtil.forOcr(getApplication(), uri)
            }
            _state.value = _state.value.copy(
                imageBytes = bytes,
                imageName = uri.lastPathSegment,
                result = "",
                progress = null,
                message = if (bytes == null) "این تصویر خوانده نشد." else null
            )
        }
    }

    fun setLanguage(language: OcrLanguage) {
        _state.value = _state.value.copy(language = language)
    }

    fun setHighAccuracy(enabled: Boolean) {
        _state.value = _state.value.copy(highAccuracy = enabled)
    }

    fun onResultChange(value: String) {
        _state.value = _state.value.copy(result = value)
    }

    fun run() {
        val bytes = _state.value.imageBytes ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(
                running = true,
                result = "",
                message = null,
                progress = "در حال آماده‌سازی…"
            )
            val info = runCatching {
                store.activeModel() ?: store.installed().firstOrNull { !it.isEmbedding }
            }.getOrNull()
            if (info == null) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = null,
                    message = "اول یک مدل چت را از تب «مدل‌ها» نصب و فعال کن."
                )
                return@launch
            }
            val file = store.file(info)
            if (!EngineProvider.ensureLoaded(file.absolutePath, vision = true)) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = null,
                    message = "مدل با پشتیبانی تصویر بالا نیامد. یک مدل vision نصب کن."
                )
                return@launch
            }
            _state.value = _state.value.copy(modelName = info.displayName)

            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            if (bitmap == null) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = null,
                    message = "تصویر باز نشد."
                )
                return@launch
            }

            val processed = withContext(Dispatchers.Default) {
                OcrImagePreprocessor.preprocess(bitmap)
            }
            bitmap.recycle()
            val tiles = withContext(Dispatchers.Default) {
                if (_state.value.highAccuracy) {
                    OcrImagePreprocessor.tiles(processed, rows = 2, cols = 2)
                } else {
                    listOf(processed)
                }
            }

            val prompt = OcrPromptBuilder.prompt(_state.value.language)
            val systemPrompt = OcrPromptBuilder.systemPrompt()
            val collected = StringBuilder()

            try {
                tiles.forEachIndexed { index, tile ->
                    _state.value = _state.value.copy(
                        progress = "بخش ${index + 1} از ${tiles.size}"
                    )
                    val jpeg = withContext(Dispatchers.Default) {
                        OcrImagePreprocessor.toJpeg(tile)
                    }
                    val text = generate(prompt, systemPrompt, jpeg)
                    if (text.isNotBlank()) {
                        if (collected.isNotEmpty()) collected.append("\n\n")
                        collected.append(text.trim())
                        _state.value = _state.value.copy(result = collected.toString())
                    }
                    if (tile !== processed) tile.recycle()
                }
                _state.value = _state.value.copy(
                    running = false,
                    progress = null,
                    message = if (collected.isBlank()) "متنی پیدا نشد." else null
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    progress = null,
                    message = "OCR متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            } finally {
                processed.recycle()
            }
        }
    }

    fun stop() {
        engine.cancel()
        job?.cancel()
        _state.value = _state.value.copy(running = false, progress = null)
    }

    fun clear() {
        _state.value = OcrUiState()
    }

    private suspend fun generate(
        prompt: String,
        systemPrompt: String,
        image: ByteArray
    ): String {
        val text = StringBuilder()
        engine.generate(
            prompt = prompt,
            params = GenParams(
                temperature = 0.1f,
                topK = 10,
                topP = 0.8f,
                maxTokens = 1024,
                systemPrompt = systemPrompt,
                image = image
            )
        ).collect { event ->
            when (event) {
                is GenEvent.Token -> text.append(event.text)
                is GenEvent.Error -> throw IllegalStateException(event.message)
                is GenEvent.Done -> Unit
            }
        }
        return text.toString()
    }
}
