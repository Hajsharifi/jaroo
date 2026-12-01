package ir.jaroo.ai

import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.ToolProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicReference

/**
 * Real on-device engine backed by LiteRT-LM.
 *
 * Loading is deliberately defensive: the GPU backend is tried first, then the
 * CPU, then the CPU with the model's own defaults, and every failure keeps its
 * reason in [lastError] so the UI can show what actually went wrong instead of
 * silently falling back to rule-based answers.
 */
class LiteRtLlmEngine(
    private val threadCount: Int = 4,
    private val maxNumTokens: Int = 2048,
    private val enableVision: Boolean = false,
    private val thinkingEnabled: Boolean = false,
    private val allowGpu: Boolean = false,
    private val log: (String) -> Unit = { Log.d(TAG, it) }
) : LlmEngine {

    private data class Plan(
        val label: String,
        val backend: Backend,
        val capTokens: Boolean,
        val vision: Boolean = false
    )

    private var engine: Engine? = null
    private val activeConversation = AtomicReference<Conversation?>(null)

    override var isLoaded: Boolean = false
        private set

    override var modelId: String = ""
        private set

    /** Human-readable reason the last load attempt failed, or null. */
    var lastError: String? = null
        private set

    /** Which backend actually came up (GPU, CPU, …). */
    var backendName: String? = null
        private set

    /** Read-only tools offered to the model for the next generations. */
    var tools: List<ToolProvider> = emptyList()

    // Every native call goes through this lock: loading while another load or a
    // generation is running used to tear the engine down underneath itself and
    // take the whole process with it.
    private val opMutex = Mutex()

    override suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        opMutex.withLock { loadLocked(modelPath) }
    }

    private suspend fun loadLocked(modelPath: String): Boolean {
        lastError = null
        backendName = null

        val file = File(modelPath)
        if (isLoaded && engine != null && modelId == file.nameWithoutExtension) return true
        unloadInternal()
        if (!file.isFile || file.length() == 0L) {
            lastError = "فایل مدل پیدا نشد یا خالی است: ${file.name}"
            return false
        }

        val failures = mutableListOf<String>()
        // GPU is opt-in: a broken GPU delegate takes the whole process down with
        // a native crash, which no try/catch here can survive.
        val plans = buildList {
            if (allowGpu) {
                add(Plan("GPU+vision", Backend.GPU(), capTokens = true, vision = true))
                add(Plan("GPU", Backend.GPU(), capTokens = true))
            }
            add(Plan("CPU", Backend.CPU(threadCount = threadCount), capTokens = true))
            add(Plan("CPU-default", Backend.CPU(threadCount = threadCount), capTokens = false))
        }

        for (plan in plans) {
            val created = tryInit(modelPath, plan, failures)
            if (created != null) {
                engine = created
                isLoaded = true
                modelId = file.nameWithoutExtension
                backendName = plan.label
                log("model ready on ${plan.label}")
                return true
            }
        }

        lastError = failures.joinToString(" | ").ifBlank { "راه‌اندازی موتور ناموفق بود" }
        log("all init attempts failed: $lastError")
        return false
    }

    private fun tryInit(modelPath: String, plan: Plan, failures: MutableList<String>): Engine? {
        var created: Engine? = null
        return try {
            val config = EngineConfig(
                modelPath = modelPath,
                backend = plan.backend,
                visionBackend = if (enableVision || plan.vision) plan.backend else null,
                maxNumTokens = if (plan.capTokens) maxNumTokens else null,
                cacheDir = null
            )
            created = Engine(config)
            created.initialize()
            created
        } catch (t: Throwable) {
            failures += "${plan.label}: ${t.javaClass.simpleName}${t.message?.let { " — $it" } ?: ""}"
            log("init failed on ${plan.label}: ${t.message}")
            runCatching { created?.close() }
            null
        }
    }

    override fun generate(prompt: String, params: GenParams): Flow<GenEvent> = callbackFlow {
        if (!opMutex.tryLock()) {
            trySend(GenEvent.Error("موتور مشغول است؛ چند لحظه بعد دوباره تلاش کن."))
            close()
            return@callbackFlow
        }
        val current = engine
        if (current == null || !isLoaded) {
            opMutex.unlock()
            trySend(GenEvent.Error(lastError ?: "مدل بارگذاری نشده است."))
            close()
            return@callbackFlow
        }

        val conversation = try {
            current.createConversation(
                ConversationConfig(
                    systemInstruction = params.systemPrompt?.let { Contents.of(it) },
                    tools = tools,
                    automaticToolCalling = true,
                    samplerConfig = SamplerConfig(
                        topK = params.topK.coerceAtLeast(1),
                        topP = params.topP.toDouble().coerceIn(0.0, 1.0),
                        temperature = params.temperature.toDouble().coerceAtLeast(0.0)
                    ),
                    maxOutputToken = params.maxTokens.takeIf { it > 0 },
                    // Gemma 4 defaults to a reasoning pass; for storage Q&A that
                    // burns the whole token budget before any visible answer.
                    thinkingConfig = ThinkingConfig(enableThinking = thinkingEnabled)
                )
            )
        } catch (t: Throwable) {
            trySend(GenEvent.Error("ساخت گفتگو ناموفق بود: ${t.message}"))
            close()
            opMutex.unlock()
            return@callbackFlow
        }

        activeConversation.set(conversation)
        val startedAt = SystemClock.elapsedRealtime()
        var firstTokenAt = 0L
        var chars = 0

        try {
            conversation.sendMessageAsync(
                message = Message.user(prompt),
                callback = object : MessageCallback {
                    override fun onMessage(message: Message) {
                        val text = message.visibleText()
                        if (text.isEmpty()) return
                        if (firstTokenAt == 0L) firstTokenAt = SystemClock.elapsedRealtime()
                        chars += text.length
                        trySend(GenEvent.Token(text))
                    }

                    override fun onDone() {
                        val endedAt = SystemClock.elapsedRealtime()
                        if (chars == 0) {
                            trySend(
                                GenEvent.Error(
                                    "مدل پاسخی تولید نکرد (backend: ${backendName ?: "?"})."
                                )
                            )
                        } else {
                            trySend(
                                GenEvent.Done(
                                    GenerationMetrics.stats(
                                        startedAtMs = startedAt,
                                        firstTokenAtMs = firstTokenAt,
                                        endedAtMs = endedAt,
                                        chars = chars
                                    )
                                )
                            )
                        }
                        close()
                    }

                    override fun onError(throwable: Throwable) {
                        if (throwable is CancellationException) {
                            close()
                        } else {
                            trySend(
                                GenEvent.Error(
                                    "خطای مدل: ${throwable.javaClass.simpleName} — ${throwable.message}"
                                )
                            )
                            close()
                        }
                    }
                },
                maxOutputToken = params.maxTokens.takeIf { it > 0 }
            )
        } catch (t: Throwable) {
            trySend(GenEvent.Error("تولید پاسخ ناموفق بود: ${t.message}"))
            close()
        }

        awaitClose {
            runCatching { conversation.cancelProcess() }
            runCatching { conversation.close() }
            activeConversation.compareAndSet(conversation, null)
            opMutex.unlock()
        }
    }

    override fun cancel() {
        runCatching { activeConversation.get()?.cancelProcess() }
    }

    override fun unload() {
        unloadInternal()
    }

    private fun unloadInternal() {
        runCatching { activeConversation.getAndSet(null)?.close() }
        runCatching { engine?.close() }
        engine = null
        isLoaded = false
        modelId = ""
        backendName = null
    }

    /**
     * LiteRT-LM streams either plain content or named channels (for example a
     * thinking channel). Prefer the visible content and skip reasoning text so
     * the UI never shows an empty bubble for a model that did answer.
     */
    private fun Message.visibleText(): String {
        val direct = toString()
        if (direct.isNotBlank()) return direct
        return channels.entries
            .filterNot { it.key.contains("think", ignoreCase = true) }
            .joinToString("") { it.value }
    }

    private companion object {
        const val TAG = "JarooLlm"
    }
}
