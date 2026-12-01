package ir.jaroo.ui.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.AnswerComposer
import ir.jaroo.ai.ChatPromptBuilder
import ir.jaroo.ai.ChatRepository
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.GenStats
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.LiteRtLlmEngine
import ir.jaroo.ai.LlmEngine
import ir.jaroo.ai.ModelStore
import ir.jaroo.ai.PromptTemplates
import ir.jaroo.ai.ScanContextBuilder
import ir.jaroo.ai.tools.StorageToolSet
import ir.jaroo.ai.tools.StorageTools
import com.google.ai.edge.litertlm.tool
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ChatEntry(
    val role: Role,
    val text: String,
    val id: Long = System.nanoTime(),
    val stats: GenStats? = null,
    val pending: Boolean = false,
    val fallback: Boolean = false
) {
    enum class Role { USER, ASSISTANT }
}

data class ChatParams(
    val temperature: Float = 0.8f,
    val topK: Int = 40,
    val topP: Float = 0.95f,
    val maxTokens: Int = 1024
)

data class ChatUiState(
    val messages: List<ChatEntry> = emptyList(),
    val input: String = "",
    val streaming: Boolean = false,
    val loadingModel: Boolean = false,
    val modelReady: Boolean = false,
    val modelName: String? = null,
    val showParams: Boolean = false,
    val params: ChatParams = ChatParams(),
    val error: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val settings by lazy { SettingsRepository(application) }
    private val store by lazy { ModelStore(File(application.filesDir, "models"), settings) }
    private val chatRepo by lazy { ChatRepository(db) }
    private val engine: LlmEngine by lazy { EngineProvider.engine }
    private val contextBuilder by lazy {
        ScanContextBuilder(
            fileRepository = FileRepository(db),
            scanRepository = ScanRepository(db),
            trashRepository = TrashRepository(db)
        )
    }

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var loadedModelId: String? = null

    init {
        viewModelScope.launch {
            val saved = runCatching { chatRepo.messages().first() }.getOrDefault(emptyList())
            val history = saved.map { message ->
                ChatEntry(
                    role = if (message.role == "user") ChatEntry.Role.USER else ChatEntry.Role.ASSISTANT,
                    text = message.content,
                    id = message.id
                )
            }
            _state.value = _state.value.copy(
                messages = history.ifEmpty { listOf(greeting()) }
            )
        }
        refreshModel()
    }

    fun refreshModel() {
        viewModelScope.launch { ensureModelLoaded(force = false) }
    }

    private suspend fun ensureModelLoaded(force: Boolean): Boolean {
        val info = runCatching {
            store.activeModel() ?: store.installed().firstOrNull()
        }.getOrNull()

        if (info == null) {
            loadedModelId = null
            _state.value = _state.value.copy(loadingModel = false, modelReady = false)
            return false
        }

        if (!force && engine.isLoaded && loadedModelId == info.id) return true

        _state.value = _state.value.copy(loadingModel = true, error = null)
        val file = store.file(info)
        val ok = runCatching { EngineProvider.ensureLoaded(file.absolutePath) }.getOrDefault(false)
        val reason = (engine as? LiteRtLlmEngine)?.lastError
        loadedModelId = if (ok) info.id else null

        _state.value = _state.value.copy(
            loadingModel = false,
            modelReady = ok,
            modelName = if (ok) info.displayName else null,
            error = if (ok) null else {
                "بارگذاری «${info.displayName}» ناموفق بود. $reason"
            }
        )
        return ok
    }

    fun onInputChange(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun toggleParams() {
        _state.value = _state.value.copy(showParams = !_state.value.showParams)
    }

    fun setTemperature(value: Float) {
        _state.value = _state.value.copy(params = _state.value.params.copy(temperature = value))
    }

    fun setTopK(value: Int) {
        _state.value = _state.value.copy(params = _state.value.params.copy(topK = value))
    }

    fun setMaxTokens(value: Int) {
        _state.value = _state.value.copy(params = _state.value.params.copy(maxTokens = value))
    }

    fun clearHistory() {
        viewModelScope.launch {
            chatRepo.clear()
            _state.value = _state.value.copy(messages = listOf(greeting()))
        }
    }

    fun send() {
        val question = _state.value.input.trim()
        if (question.isEmpty() || _state.value.streaming) return

        val history = _state.value.messages.filter { it.text.isNotBlank() && !it.pending }
        val userEntry = ChatEntry(ChatEntry.Role.USER, question)
        val assistantId = System.nanoTime()
        val assistantEntry = ChatEntry(
            role = ChatEntry.Role.ASSISTANT,
            text = "",
            id = assistantId,
            pending = true
        )

        _state.value = _state.value.copy(
            messages = _state.value.messages + userEntry + assistantEntry,
            input = "",
            streaming = true,
            error = null
        )
        viewModelScope.launch { runCatching { chatRepo.add("user", question) } }

        viewModelScope.launch {
            try {
                if (!engine.isLoaded) {
                    ensureModelLoaded(force = true)
                }
                val summary = withContext(Dispatchers.IO) {
                    runCatching { contextBuilder.buildSummary() }.getOrNull()
                }

                if (!engine.isLoaded) {
                    streamDeterministic(assistantId, question, summary)
                } else {
                    streamFromModel(assistantId, question, summary, history)
                }
            } catch (t: Throwable) {
                append(assistantId, "\n\n⚠️ ${t.message ?: "خطا در تولید پاسخ"}")
            } finally {
                markSettled(assistantId)
                _state.value = _state.value.copy(streaming = false)
                val text = _state.value.messages.firstOrNull { it.id == assistantId }?.text.orEmpty()
                if (text.isNotBlank()) {
                    viewModelScope.launch { runCatching { chatRepo.add("assistant", text) } }
                }
            }
        }
    }

    private suspend fun streamFromModel(
        assistantId: Long,
        question: String,
        summary: ir.jaroo.ai.ScanSummary?,
        history: List<ChatEntry>
    ) {
        val context = summary?.let { contextBuilder.toPromptContext(it) }

        // The model may inspect storage through read-only tools while answering.
        (engine as? LiteRtLlmEngine)?.tools =
            summary?.let { listOf(tool(StorageToolSet(StorageTools(it)))) } ?: emptyList()

        val prompt = ChatPromptBuilder.build(
            system = PromptTemplates.system,
            context = context,
            history = pairs(history),
            question = question
        )
        val params = _state.value.params
        var produced = false

        engine.generate(
            prompt = prompt,
            params = GenParams(
                temperature = params.temperature,
                topK = params.topK,
                topP = params.topP,
                maxTokens = params.maxTokens
            )
        ).collect { event ->
            when (event) {
                is GenEvent.Token -> {
                    produced = true
                    append(assistantId, event.text)
                }
                is GenEvent.Done -> setStats(assistantId, event.stats)
                is GenEvent.Error -> {
                    if (!produced) {
                        streamDeterministic(assistantId, question, summary)
                    } else {
                        append(assistantId, "\n\n⚠️ ${event.message}")
                    }
                }
            }
        }
    }

    private suspend fun streamDeterministic(
        assistantId: Long,
        question: String,
        summary: ir.jaroo.ai.ScanSummary?
    ) {
        val answer = runCatching { AnswerComposer.compose(question, summary) }
            .getOrElse { "فعلاً نمی‌توانم پاسخ بدهم." }
        append(assistantId, answer, fallback = true)
    }

    fun stop() {
        engine.cancel()
        _state.value = _state.value.copy(streaming = false)
    }

    fun askSuggestion(text: String) {
        _state.value = _state.value.copy(input = text)
        send()
    }

    private fun append(id: Long, chunk: String, fallback: Boolean = false) {
        _state.value = _state.value.copy(
            messages = _state.value.messages.map { entry ->
                if (entry.id == id) {
                    entry.copy(
                        text = entry.text + chunk,
                        pending = false,
                        fallback = entry.fallback || fallback
                    )
                } else {
                    entry
                }
            }
        )
    }

    private fun setStats(id: Long, stats: GenStats) {
        _state.value = _state.value.copy(
            messages = _state.value.messages.map { entry ->
                if (entry.id == id) entry.copy(stats = stats) else entry
            }
        )
    }

    private fun markSettled(id: Long) {
        _state.value = _state.value.copy(
            messages = _state.value.messages.map { entry ->
                if (entry.id == id) entry.copy(pending = false) else entry
            }
        )
    }

    private fun pairs(messages: List<ChatEntry>): List<ChatPromptBuilder.Turn> {
        val turns = mutableListOf<ChatPromptBuilder.Turn>()
        var pendingUser: String? = null
        for (message in messages) {
            when (message.role) {
                ChatEntry.Role.USER -> pendingUser = message.text
                ChatEntry.Role.ASSISTANT -> {
                    turns += ChatPromptBuilder.Turn(pendingUser.orEmpty(), message.text)
                    pendingUser = null
                }
            }
        }
        return turns
    }

    private fun greeting() = ChatEntry(
        role = ChatEntry.Role.ASSISTANT,
        text = "سلام! من جارو هستم. دربارهٔ نتیجهٔ اسکن بپرس؛ " +
            "همهٔ پاسخ‌ها از دادهٔ همین گوشی می‌آید و جایی فرستاده نمی‌شود."
    )
}
