package ir.jaroo.ui.chat

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.AnswerComposer
import ir.jaroo.ai.ChatIntent
import ir.jaroo.ai.CleanupIntent
import ir.jaroo.ai.ChatMode
import ir.jaroo.ai.ChatPromptBuilder
import ir.jaroo.ai.ChatRepository
import ir.jaroo.ai.EngineProvider
import ir.jaroo.ai.GenEvent
import ir.jaroo.ai.GenParams
import ir.jaroo.ai.GenStats
import ir.jaroo.ai.LiteRtLlmEngine
import ir.jaroo.ai.LlmEngine
import ir.jaroo.ai.ModelStore
import ir.jaroo.ai.PromptTemplates
import ir.jaroo.ai.RestoreIntent
import ir.jaroo.ai.ScanContextBuilder
import ir.jaroo.ai.ScanSummary
import ir.jaroo.ai.tools.StorageToolSet
import ir.jaroo.ai.tools.StorageTools
import ir.jaroo.ui.category.CleanupPlan
import ir.jaroo.ui.category.CleanupPlanner
import com.google.ai.edge.litertlm.tool
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.TrashEntry
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.DuplicateReconciler
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import ir.jaroo.util.ImageUtil
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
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
    /** Who produced this answer. Only [Source.MODEL] answers are replayed as history. */
    val source: Source = Source.MODEL,
    /** True when the answer was grounded in the last scan. */
    val grounded: Boolean = false,
    /** Photo sent with this turn, kept only in memory so the bubble can show it. */
    val image: ByteArray? = null
) {
    enum class Role { USER, ASSISTANT }

    enum class Source { MODEL, RULE, GREETING, ERROR }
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
    val mode: ChatMode = ChatMode.AUTO,
    val pendingImage: ByteArray? = null,
    val preparingImage: Boolean = false,
    val showParams: Boolean = false,
    val params: ChatParams = ChatParams(),
    val error: String? = null,
    val pendingPlan: CleanupPlan? = null,
    val planBusy: Boolean = false,
    val pendingRestore: TrashEntry? = null,
    val restoreBusy: Boolean = false,
    val historyQuery: String = ""
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val settings by lazy { SettingsRepository(application) }
    private val store by lazy { ModelStore(File(application.filesDir, "models"), settings) }
    private val chatRepo by lazy { ChatRepository(db) }
    private val engine: LlmEngine by lazy { EngineProvider.engine }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }
    private val duplicateReconciler by lazy { DuplicateReconciler(fileRepo, scanRepo) }
    private val trashManager by lazy {
        TrashManager(
            trashRoot = TrashManager.rootFor(getApplication<Application>()),
            repository = trashRepo,
            notifier = AndroidMediaStoreNotifier(getApplication<Application>())
        )
    }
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

    fun attachImage(uri: Uri) {
        _state.value = _state.value.copy(preparingImage = true, error = null)
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                ImageUtil.fromUri(getApplication<Application>(), uri)
            }
            _state.value = _state.value.copy(
                preparingImage = false,
                pendingImage = bytes,
                error = if (bytes == null) "این تصویر خوانده نشد؛ تصویر دیگری انتخاب کن." else null
            )
        }
    }

    fun clearImage() {
        _state.value = _state.value.copy(pendingImage = null)
    }

    private suspend fun ensureModelLoaded(force: Boolean, vision: Boolean = false): Boolean {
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
        val ok = runCatching {
            EngineProvider.ensureLoaded(file.absolutePath, vision = vision)
        }.getOrDefault(false)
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

    fun setHistoryQuery(value: String) {
        _state.value = _state.value.copy(historyQuery = value)
    }

    fun setMode(mode: ChatMode) {
        _state.value = _state.value.copy(mode = mode)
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

        if (RestoreIntent.matches(question)) {
            _state.value = _state.value.copy(
                messages = _state.value.messages + ChatEntry(ChatEntry.Role.USER, question),
                input = "",
                error = null
            )
            viewModelScope.launch { runCatching { chatRepo.add("user", question) } }
            proposeRestore()
            return
        }

        if (CleanupIntent.matches(question)) {
            _state.value = _state.value.copy(
                messages = _state.value.messages + ChatEntry(ChatEntry.Role.USER, question),
                input = "",
                error = null
            )
            viewModelScope.launch { runCatching { chatRepo.add("user", question) } }
            proposeCleanup()
            return
        }

        val history = _state.value.messages.filter { it.text.isNotBlank() && !it.pending }
        val image = _state.value.pendingImage
        // A photo question is answered by looking at the picture, not the scan.
        val storage = image == null && ChatIntent.resolve(_state.value.mode, question)
        val userEntry = ChatEntry(ChatEntry.Role.USER, question, image = image)
        val assistantId = System.nanoTime()
        val assistantEntry = ChatEntry(
            role = ChatEntry.Role.ASSISTANT,
            text = "",
            id = assistantId,
            pending = true,
            grounded = storage
        )

        _state.value = _state.value.copy(
            messages = _state.value.messages + userEntry + assistantEntry,
            input = "",
            pendingImage = null,
            streaming = true,
            error = null
        )
        viewModelScope.launch {
            val stored = if (image != null) "🖼 [تصویر] $question" else question
            runCatching { chatRepo.add("user", stored) }
        }

        viewModelScope.launch {
            try {
                if (!engine.isLoaded || (image != null && !visionReady())) {
                    ensureModelLoaded(force = true, vision = image != null)
                }
                if (!engine.isLoaded) {
                    if (storage) {
                        val summary = summaryOrNull()
                        streamDeterministic(assistantId, question, summary)
                    } else {
                        failWithoutModel(assistantId)
                    }
                } else {
                    streamFromModel(assistantId, question, storage, history, image)
                }
            } catch (t: Throwable) {
                append(assistantId, "\n\n⚠️ ${t.message ?: "خطا در تولید پاسخ"}", ChatEntry.Source.ERROR)
            } finally {
                markSettled(assistantId)
                _state.value = _state.value.copy(streaming = false)
                remember(assistantId)
            }
        }
    }

    private suspend fun streamFromModel(
        assistantId: Long,
        question: String,
        storage: Boolean,
        history: List<ChatEntry>,
        image: ByteArray?
    ) {
        val summary = if (storage) summaryOrNull() else null
        val context = summary?.let { contextBuilder.toPromptContext(it) }

        // Storage tools are only offered for storage questions; attaching them to
        // every prompt made the model route even "tell me a joke" through them.
        (engine as? LiteRtLlmEngine)?.tools =
            if (storage && summary != null) {
                listOf(tool(StorageToolSet(StorageTools(summary))))
            } else {
                emptyList()
            }

        val prompt = ChatPromptBuilder.build(
            context = context,
            history = pairs(history),
            question = question
        )
        val params = _state.value.params
        var produced = false

        engine.generate(
            prompt = prompt,
            params = GenParams(
                temperature = if (image != null) 0.4f else params.temperature,
                topK = params.topK,
                topP = params.topP,
                maxTokens = if (image != null) 512 else params.maxTokens,
                systemPrompt = if (image != null) PromptTemplates.vision() else PromptTemplates.system(storage),
                image = image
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
                        // A storage question still has a truthful, number-free
                        // answer; a general or photo question does not, so say
                        // what failed instead of silently answering about the scan.
                        if (storage && image == null) {
                            streamDeterministic(assistantId, question, summary)
                        } else {
                            append(
                                assistantId,
                                "⚠️ مدل پاسخی نداد: ${event.message}\n" +
                                    "از تب «مدل‌ها» دکمهٔ «آزمایش» را بزن و دوباره بپرس.",
                                ChatEntry.Source.ERROR
                            )
                        }
                    } else {
                        append(assistantId, "\n\n⚠️ ${event.message}")
                    }
                }
            }
        }
    }

    private fun visionReady(): Boolean = (engine as? LiteRtLlmEngine)?.visionReady == true

    private suspend fun summaryOrNull(): ScanSummary? = withContext(Dispatchers.IO) {
        runCatching { contextBuilder.buildSummary() }.getOrNull()
    }

    private suspend fun streamDeterministic(
        assistantId: Long,
        question: String,
        summary: ScanSummary?
    ) {
        val answer = runCatching { AnswerComposer.compose(question, summary) }
            .getOrElse { "فعلاً نمی‌توانم پاسخ بدهم." }
        append(assistantId, answer, ChatEntry.Source.RULE)
    }

    private fun failWithoutModel(assistantId: Long) {
        val reason = (engine as? LiteRtLlmEngine)?.lastError
        append(
            assistantId,
            buildString {
                appendLine("⚠️ برای پاسخ به این سؤال به یک مدل فعال نیاز است.")
                if (!reason.isNullOrBlank()) appendLine("علت: $reason")
                append("از تب «مدل‌ها» یک مدل نصب و فعال کن؛ پاسخ‌های قاعده‌محور فقط برای سؤال‌های حافظه کار می‌کنند.")
            },
            ChatEntry.Source.ERROR
        )
    }

    fun stop() {
        engine.cancel()
        _state.value = _state.value.copy(streaming = false)
    }

    fun askSuggestion(text: String) {
        _state.value = _state.value.copy(input = text)
        send()
    }

    /**
     * Offers the safe part of a cleanup as a plan. Only the extra duplicate
     * copies are included; the plan is never executed until the user confirms.
     */
    private fun proposeCleanup() {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            if (session == null) {
                addAssistant("اول از داشبورد یک اسکن اجرا کن تا بتوانم طرح پاک‌سازی بسازم.")
                return@launch
            }
            val files = withContext(Dispatchers.IO) { fileRepo.getAllFilesBySession(session.id) }
            val pinned = runCatching { settings.pinnedPaths.first() }.getOrDefault(emptySet())
            val plan = withContext(Dispatchers.Default) {
                CleanupPlanner.build(files, pinned)
            }
            if (plan.isEmpty) {
                addAssistant("در اسکن آخر نسخهٔ تکراری‌ای پیدا نشد که بتوانم پیشنهاد حذف بدهم.")
                return@launch
            }
            addAssistant(
                "این طرح فقط نسخه‌های اضافی تکراری‌ها را پیشنهاد می‌کند؛ از هر گروه یک " +
                    "نسخه می‌ماند. ${plan.groups.toPersianDigits()} گروه، " +
                    "${plan.count.toPersianDigits()} فایل، " +
                    "${plan.bytes.formatBytesPrecise()}. تا دکمهٔ تأیید را نزنی هیچ فایلی " +
                    "جابه‌جا نمی‌شود."
            )
            _state.value = _state.value.copy(pendingPlan = plan, pendingRestore = null)
        }
    }

    fun confirmPlan() {
        val plan = _state.value.pendingPlan ?: return
        if (_state.value.planBusy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(planBusy = true)
            if (plan.keepPaths.any { !File(it).isFile }) {
                addAssistant(
                    "نسخهٔ نگه‌داشتنی یکی از گروه‌ها دیگر روی گوشی نیست؛ طرح لغو شد. " +
                        "یک اسکن تازه بزن."
                )
                _state.value = _state.value.copy(pendingPlan = null, planBusy = false)
                return@launch
            }
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
            val files = withContext(Dispatchers.IO) {
                session?.let { fileRepo.getAllFilesBySession(it.id) }.orEmpty()
            }
            val selected = files.filter { it.id in plan.ids }
            val result = withContext(Dispatchers.IO) { trashManager.moveToTrash(selected) }
            session?.let { current ->
                withContext(Dispatchers.IO) { duplicateReconciler.reconcile(current.id) }
            }
            addAssistant(
                if (result.moved > 0) {
                    "${result.moved.toPersianDigits()} فایل به سبد منتقل شد. برای آزادسازی " +
                        "فضا، سبد را با تأیید خودت خالی کن."
                } else {
                    "انتقال به سبد ممکن نشد؛ شاید فایل‌ها از قبل جابه‌جا شده‌اند."
                }
            )
            _state.value = _state.value.copy(pendingPlan = null, planBusy = false)
        }
    }

    fun cancelPlan() {
        _state.value = _state.value.copy(pendingPlan = null)
    }

    private fun proposeRestore() {
        viewModelScope.launch {
            val entry = withContext(Dispatchers.IO) { trashRepo.getActiveEntriesSync().firstOrNull() }
            if (entry == null) {
                addAssistant("سبد بازیافت خالی است.")
                return@launch
            }
            addAssistant(
                "آخرین مورد در سبد: «${entry.name}» " +
                    "(${entry.sizeBytes.formatBytesPrecise()}). اگر تأیید کنی، به مسیر اصلی " +
                    "برمی‌گردد. تا تأیید تو هیچ فایلی جابه‌جا نمی‌شود."
            )
            _state.value = _state.value.copy(pendingRestore = entry, pendingPlan = null)
        }
    }

    fun confirmRestore() {
        val entry = _state.value.pendingRestore ?: return
        if (_state.value.restoreBusy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(restoreBusy = true)
            val result = withContext(Dispatchers.IO) { trashManager.restore(listOf(entry.id)) }
            if (result.restored > 0) {
                val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() }
                session?.let { current ->
                    withContext(Dispatchers.IO) { duplicateReconciler.reconcile(current.id) }
                }
            }
            addAssistant(
                if (result.restored > 0) {
                    "«${entry.name}» بازگردانده شد."
                } else {
                    "بازگردانی ممکن نشد؛ فایل ممکن است از قبل بازگردانده شده باشد."
                }
            )
            _state.value = _state.value.copy(pendingRestore = null, restoreBusy = false)
        }
    }

    fun cancelRestore() {
        _state.value = _state.value.copy(pendingRestore = null)
    }

    private fun addAssistant(
        text: String,
        source: ChatEntry.Source = ChatEntry.Source.RULE
    ) {
        _state.value = _state.value.copy(
            messages = _state.value.messages + ChatEntry(
                role = ChatEntry.Role.ASSISTANT,
                text = text,
                source = source
            )
        )
    }

    /** Saves only real model answers: rule-based text must not teach the model its own limits. */
    private suspend fun remember(id: Long) {
        val entry = _state.value.messages.firstOrNull { it.id == id } ?: return
        if (entry.text.isBlank()) return
        if (entry.source != ChatEntry.Source.MODEL) return
        runCatching { chatRepo.add("assistant", entry.text) }
    }

    private fun append(
        id: Long,
        chunk: String,
        source: ChatEntry.Source? = null
    ) {
        _state.value = _state.value.copy(
            messages = _state.value.messages.map { entry ->
                if (entry.id == id) {
                    entry.copy(
                        text = entry.text + chunk,
                        pending = false,
                        source = source ?: entry.source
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

    /**
     * Only model answers become history. Greetings, rule-based text and errors
     * are skipped, and an assistant turn without a user question before it is
     * dropped — otherwise the canned "ask me about your scan" line anchored
     * every later answer to the storage topic.
     */
    private fun pairs(messages: List<ChatEntry>): List<ChatPromptBuilder.Turn> {
        val turns = mutableListOf<ChatPromptBuilder.Turn>()
        var pendingUser: String? = null
        for (message in messages) {
            when (message.role) {
                ChatEntry.Role.USER -> pendingUser = message.text
                ChatEntry.Role.ASSISTANT -> {
                    if (message.source != ChatEntry.Source.MODEL || isCanned(message.text)) {
                        continue
                    }
                    val user = pendingUser ?: continue
                    turns += ChatPromptBuilder.Turn(user, message.text)
                    pendingUser = null
                }
            }
        }
        return turns
    }

    /** Text that older versions stored as if the model had said it. */
    private fun isCanned(text: String): Boolean =
        text.startsWith("سلام! من جارو هستم") ||
            text.startsWith("می‌توانم دربارهٔ نتیجهٔ اسکن") ||
            text.startsWith("هنوز اسکنی انجام نشده") ||
            text.startsWith("در سبد بازیافت") ||
            text.startsWith("بیشترین حجم اشغال‌شده") ||
            text.startsWith("این دسته‌ها معمولاً")

    private fun greeting() = ChatEntry(
        role = ChatEntry.Role.ASSISTANT,
        text = "سلام! من جارو هستم — دستیار آفلاین گوشی‌ات. " +
            "هر چی خواستی بپرس؛ اگر دربارهٔ فایل‌ها و فضای گوشی بپرسی، نتیجهٔ اسکن را هم بررسی می‌کنم.",
        source = ChatEntry.Source.GREETING
    )
}
