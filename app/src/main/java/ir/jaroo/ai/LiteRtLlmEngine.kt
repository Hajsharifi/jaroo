package ir.jaroo.ai

import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicReference

/**
 * Real on-device engine backed by LiteRT-LM.
 *
 * Loads the model on the GPU when the device supports it and falls back to the
 * CPU otherwise. Each generation gets a fresh conversation so sampling params
 * can change between turns; the conversation is closed as soon as the stream
 * ends or is cancelled.
 */
class LiteRtLlmEngine(
    private val threadCount: Int = 4,
    private val maxNumTokens: Int = 4096,
    private val enableVision: Boolean = false,
    private val log: (String) -> Unit = {}
) : LlmEngine {

    private var engine: Engine? = null
    private val activeConversation = AtomicReference<Conversation?>(null)

    override var isLoaded: Boolean = false
        private set

    override var modelId: String = ""
        private set

    override suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        unload()

        if (!File(modelPath).isFile) {
            log("model file missing: $modelPath")
            return@withContext false
        }

        val loaded = tryInit(modelPath, gpu = true) ?: tryInit(modelPath, gpu = false)
        if (loaded == null) {
            log("engine initialization failed for $modelPath")
            return@withContext false
        }

        engine = loaded
        isLoaded = true
        modelId = File(modelPath).nameWithoutExtension
        true
    }

    private fun tryInit(modelPath: String, gpu: Boolean): Engine? = try {
        val backend = if (gpu) Backend.GPU() else Backend.CPU(threadCount = threadCount)
        val config = EngineConfig(
            modelPath = modelPath,
            backend = backend,
            visionBackend = if (enableVision) backend else null,
            maxNumTokens = maxNumTokens,
            cacheDir = File(modelPath).parent
        )
        val created = Engine(config)
        created.initialize()
        log("engine ready on ${backend.name}")
        created
    } catch (t: Throwable) {
        log("engine init failed on ${if (gpu) "GPU" else "CPU"}: ${t.message}")
        null
    }

    override fun generate(prompt: String, params: GenParams): Flow<GenEvent> = callbackFlow {
        val current = engine
        if (current == null || !isLoaded) {
            trySend(GenEvent.Error("مدل بارگذاری نشده است."))
            close()
            return@callbackFlow
        }

        val conversation = try {
            current.createConversation(
                ConversationConfig(
                    systemInstruction = params.systemPrompt?.let { Contents.of(it) },
                    samplerConfig = SamplerConfig(
                        topK = params.topK.coerceAtLeast(1),
                        topP = params.topP.toDouble().coerceIn(0.0, 1.0),
                        temperature = params.temperature.toDouble().coerceAtLeast(0.0)
                    ),
                    maxOutputToken = params.maxTokens.takeIf { it > 0 }
                )
            )
        } catch (t: Throwable) {
            trySend(GenEvent.Error(t.message ?: "ساخت گفتگو ناموفق بود"))
            close()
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
                        val text = message.toString()
                        if (text.isEmpty()) return
                        if (firstTokenAt == 0L) firstTokenAt = SystemClock.elapsedRealtime()
                        chars += text.length
                        trySend(GenEvent.Token(text))
                    }

                    override fun onDone() {
                        val endedAt = SystemClock.elapsedRealtime()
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
                        close()
                    }

                    override fun onError(throwable: Throwable) {
                        if (throwable is CancellationException) {
                            close()
                        } else {
                            trySend(GenEvent.Error(throwable.message ?: "خطای مدل"))
                            close()
                        }
                    }
                },
                maxOutputToken = params.maxTokens.takeIf { it > 0 }
            )
        } catch (t: Throwable) {
            trySend(GenEvent.Error(t.message ?: "تولید پاسخ ناموفق بود"))
            close()
        }

        awaitClose {
            runCatching { conversation.cancelProcess() }
            runCatching { conversation.close() }
            activeConversation.compareAndSet(conversation, null)
        }
    }

    override fun cancel() {
        runCatching { activeConversation.get()?.cancelProcess() }
    }

    override fun unload() {
        runCatching { activeConversation.getAndSet(null)?.close() }
        runCatching { engine?.close() }
        engine = null
        isLoaded = false
        modelId = ""
    }
}
