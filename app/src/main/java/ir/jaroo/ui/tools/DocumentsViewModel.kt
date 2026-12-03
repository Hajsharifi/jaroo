package ir.jaroo.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.EmbeddingProvider
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.ModelCatalog
import ir.jaroo.ai.ModelStore
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.DocumentSummary
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.documents.DocumentChunker
import ir.jaroo.documents.DocumentHit
import ir.jaroo.documents.DocumentIndexer
import ir.jaroo.documents.DocumentSearch
import ir.jaroo.documents.DocumentTextExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DocumentsUiState(
    val loading: Boolean = true,
    val documents: List<ScannedFile> = emptyList(),
    val selected: ScannedFile? = null,
    val text: String? = null,
    val summary: String? = null,
    val running: Boolean = false,
    val message: String? = null,
    val query: String = "",
    val hits: List<DocumentHit> = emptyList(),
    val answer: String = ""
)

/**
 * Local document tools: extract text, summarize with the chat model, index
 * chunks with the embedding model, and answer questions with citations.
 */
class DocumentsViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val chunkDao by lazy { db.documentChunkDao() }
    private val summaryDao by lazy { db.documentSummaryDao() }
    private val settings by lazy { SettingsRepository(application) }
    private val store by lazy { ModelStore(File(application.filesDir, "models"), settings) }
    private val engine = EngineProvider.engine
    private val embedding = EmbeddingProvider.engine

    private var job: Job? = null
    private val _state = MutableStateFlow(DocumentsUiState())
    val state: StateFlow<DocumentsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val documents = session?.let {
                withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(it.id) }
            }.orEmpty().filter {
                it.kind == "DOCUMENT" && DocumentTextExtractor.isSupported(it.path)
            }
            _state.value = _state.value.copy(
                loading = false,
                documents = documents,
                message = if (documents.isEmpty()) {
                    "سند txt یا docx در اسکن آخر پیدا نشد."
                } else {
                    null
                }
            )
        }
    }

    fun select(file: ScannedFile) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                selected = file,
                text = null,
                summary = null,
                hits = emptyList(),
                answer = "",
                message = null
            )
            val text = withContext(Dispatchers.IO) {
                DocumentTextExtractor.extract(file.path)
            }
            val cached = withContext(Dispatchers.IO) { summaryDao.get(file.path) }
            _state.value = _state.value.copy(
                text = text,
                summary = cached?.summary,
                message = if (text == null) "متن این سند خوانده نشد." else null
            )
        }
    }

    fun clearSelection() {
        _state.value = _state.value.copy(
            selected = null,
            text = null,
            summary = null,
            hits = emptyList(),
            answer = ""
        )
    }

    fun summarize() {
        val file = _state.value.selected ?: return
        val text = _state.value.text ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(running = true, message = null, summary = null)
            if (!ensureChatModel()) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "اول یک مدل چت را از تب «مدل‌ها» نصب و فعال کن."
                )
                return@launch
            }
            try {
                val chunks = DocumentChunker.chunk(text).take(6)
                val parts = chunks.mapIndexed { index, chunk ->
                    generate(
                        prompt = "این بخش از سند را در ۲ تا ۴ جملهٔ فارسی خلاصه کن:\n\n$chunk",
                        systemPrompt = "تو یک خلاصه‌ساز دقیق فارسی هستی.",
                        maxTokens = 320
                    )
                }
                val combined = parts.joinToString("\n\n")
                val summary = if (parts.size > 1) {
                    generate(
                        prompt = "این خلاصه‌های بخش‌های یک سند را در یک خلاصهٔ منسجم فارسی ترکیب کن:\n\n$combined",
                        systemPrompt = "تو یک ویراستار فارسی هستی.",
                        maxTokens = 420
                    )
                } else {
                    combined
                }
                val modelId = activeChatModelId()
                withContext(Dispatchers.IO) {
                    summaryDao.upsert(
                        DocumentSummary(
                            path = file.path,
                            summary = summary,
                            modelId = modelId
                        )
                    )
                }
                _state.value = _state.value.copy(
                    running = false,
                    summary = summary,
                    message = "خلاصه آماده شد."
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "خلاصه‌سازی متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun indexDocument() {
        val file = _state.value.selected ?: return
        val text = _state.value.text ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(running = true, message = null)
            if (!ensureEmbeddingModel()) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "اول مدل جست‌وجو را از تب «مدل‌ها» دانلود کن."
                )
                return@launch
            }
            try {
                val indexer = DocumentIndexer(
                    chunkDao = chunkDao,
                    embedder = embedding,
                    modelId = ModelCatalog.defaultEmbedding.id
                )
                val stored = withContext(Dispatchers.IO) {
                    indexer.index(file.path, file.name, text)
                }
                _state.value = _state.value.copy(
                    running = false,
                    message = if (stored > 0) {
                        "$stored بخش برای جست‌وجو ایندکس شد."
                    } else {
                        "چیزی برای ایندکس نبود."
                    }
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "ایندکس سند متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun onQueryChange(value: String) {
        _state.value = _state.value.copy(query = value)
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(running = true, message = null, hits = emptyList(), answer = "")
            if (!ensureEmbeddingModel()) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "اول مدل جست‌وجو را از تب «مدل‌ها» دانلود کن."
                )
                return@launch
            }
            try {
                val vector = embedding.embedText(query)
                if (vector == null) {
                    _state.value = _state.value.copy(
                        running = false,
                        message = "پرسش به بردار تبدیل نشد."
                    )
                    return@launch
                }
                val chunks = withContext(Dispatchers.IO) { chunkDao.all() }
                val hits = DocumentSearch.rank(vector, chunks)
                _state.value = _state.value.copy(
                    running = false,
                    hits = hits,
                    message = if (hits.isEmpty()) {
                        "چیزی پیدا نشد. اول سند را ایندکس کن."
                    } else {
                        null
                    }
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "جست‌وجو متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun ask() {
        val query = _state.value.query.trim()
        val hits = _state.value.hits
        if (query.isEmpty() || hits.isEmpty()) return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = _state.value.copy(running = true, message = null, answer = "")
            if (!ensureChatModel()) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "اول یک مدل چت را از تب «مدل‌ها» نصب و فعال کن."
                )
                return@launch
            }
            try {
                val context = hits.joinToString("\n\n") { hit ->
                    "[${hit.chunk.name} · بخش ${hit.chunk.chunkIndex + 1}]\n${hit.chunk.text}"
                }
                val answer = generate(
                    prompt = "فقط بر اساس متن‌های زیر پاسخ بده. اگر پاسخ در آن‌ها نبود " +
                        "بگو «در اسناد پیدا نشد». در پایان منابع را فهرست کن.\n\n" +
                        "$context\n\nسؤال: $query",
                    systemPrompt = "تو یک دستیار پژوهشی فارسی هستی که فقط بر اساس متن داده‌شده پاسخ می‌دهد.",
                    maxTokens = 700
                )
                _state.value = _state.value.copy(
                    running = false,
                    answer = answer,
                    message = "پاسخ آماده شد."
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    running = false,
                    message = "پاسخ‌دهی متوقف شد: ${t.message ?: "دلیل نامشخص"}"
                )
            }
        }
    }

    fun stop() {
        engine.cancel()
        job?.cancel()
        _state.value = _state.value.copy(running = false)
    }

    private suspend fun ensureChatModel(): Boolean {
        val info = runCatching {
            store.activeModel() ?: store.installed().firstOrNull { !it.isEmbedding }
        }.getOrNull() ?: return false
        return EngineProvider.ensureLoaded(store.file(info).absolutePath, vision = false)
    }

    private suspend fun ensureEmbeddingModel(): Boolean {
        val info = ModelCatalog.defaultEmbedding
        val file = File(
            getApplication<Application>().filesDir,
            "models/${info.effectiveFileName}"
        )
        if (!file.isFile) return false
        return EmbeddingProvider.ensureLoaded(file.absolutePath)
    }

    private suspend fun activeChatModelId(): String =
        runCatching {
            store.activeModel()?.id ?: store.installed().firstOrNull { !it.isEmbedding }?.id
        }.getOrNull() ?: "chat"

    private suspend fun generate(
        prompt: String,
        systemPrompt: String,
        maxTokens: Int
    ): String {
        val text = StringBuilder()
        engine.generate(
            prompt = prompt,
            params = GenParams(
                temperature = 0.3f,
                topK = 20,
                topP = 0.9f,
                maxTokens = maxTokens,
                systemPrompt = systemPrompt
            )
        ).collect { event ->
            when (event) {
                is GenEvent.Token -> text.append(event.text)
                is GenEvent.Error -> throw IllegalStateException(event.message)
                is GenEvent.Done -> Unit
            }
        }
        return text.toString().trim()
    }
}
