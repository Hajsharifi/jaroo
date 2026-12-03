package ir.jaroo.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.ModelStore
import ir.jaroo.data.repo.SettingsRepository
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
    val message: String? = null
)

/**
 * Experimental Persian OCR through the local vision model. It is not a
 * bounding-box OCR engine; it transcribes the visible text and may make
 * mistakes, so the result is editable and copyable.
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
                ImageUtil.fromUri(getApplication(), uri)
            }
            _state.value = _state.value.copy(
                imageBytes = bytes,
                imageName = uri.lastPathSegment,
                result = "",
                message = if (bytes == null) "این تصویر خوانده نشد." else null
            )
        }
    }

    fun run() {
        val bytes = _state.value.imageBytes ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(running = true, result = "", message = null)
            val info = runCatching {
                store.activeModel() ?: store.installed().firstOrNull { !it.isEmbedding }
            }.getOrNull()
            if (info == null) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "اول یک مدل چت را از تب «مدل‌ها» نصب و فعال کن."
                )
                return@launch
            }
            val file = store.file(info)
            if (!EngineProvider.ensureLoaded(file.absolutePath, vision = true)) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "مدل با پشتیبانی تصویر بالا نیامد. یک مدل vision نصب کن."
                )
                return@launch
            }

            val prompt = "متن فارسی این تصویر را دقیق و خط‌به‌خط بنویس. " +
                "اگر جدول است، ستون‌ها را با | جدا کن. " +
                "اگر متنی در تصویر نیست، فقط بنویس: متنی پیدا نشد."
            try {
                engine.generate(
                    prompt = prompt,
                    params = GenParams(
                        temperature = 0.2f,
                        topK = 20,
                        topP = 0.9f,
                        maxTokens = 1024,
                        systemPrompt = "تو یک OCR دقیق فارسی هستی. فقط متن دیده‌شده را برگردان.",
                        image = bytes
                    )
                ).collect { event ->
                    when (event) {
                        is GenEvent.Token -> _state.value = _state.value.copy(
                            result = _state.value.result + event.text
                        )
                        is GenEvent.Done -> _state.value = _state.value.copy(running = false)
                        is GenEvent.Error -> _state.value = _state.value.copy(
                            running = false,
                            message = event.message
                        )
                    }
                }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "OCR متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun stop() {
        engine.cancel()
        job?.cancel()
        _state.value = _state.value.copy(running = false)
    }

    fun clear() {
        _state.value = OcrUiState()
    }
}
