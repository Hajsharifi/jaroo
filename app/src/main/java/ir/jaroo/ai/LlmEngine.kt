package ir.jaroo.ai

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.atomic.AtomicBoolean

/** Sampling knobs for one generation. */
data class GenParams(
    val temperature: Float = 0.8f,
    val topK: Int = 40,
    val topP: Float = 0.95f,
    val maxTokens: Int = 1024,
    val systemPrompt: String? = null,
    /** JPEG bytes for a vision request; null for text-only generation. */
    val image: ByteArray? = null
)

/** Measured cost of one generation. Token counts are estimated from text. */
data class GenStats(
    val ttftMs: Long,
    val tokenCount: Int,
    val tokensPerSecond: Double
)

/** Streamed result of a generation. */
sealed interface GenEvent {
    data class Token(val text: String) : GenEvent
    data class Done(val stats: GenStats) : GenEvent
    data class Error(val message: String) : GenEvent
}

/**
 * Abstraction over a local text-generation engine.
 *
 * Generations stream [GenEvent]s so the UI can render tokens as they arrive,
 * show a real stop button, and report time-to-first-token and throughput.
 */
interface LlmEngine {
    val isLoaded: Boolean
    val modelId: String

    suspend fun load(modelPath: String): Boolean

    fun generate(prompt: String, params: GenParams = GenParams()): Flow<GenEvent>

    fun cancel()

    fun unload()
}

/**
 * Engine used when no inference backend is available. It never pretends to
 * reason; callers fall back to deterministic explanations instead.
 */
class UnavailableLlmEngine(
    override val modelId: String = "none"
) : LlmEngine {
    override val isLoaded: Boolean = false

    override suspend fun load(modelPath: String): Boolean = false

    override fun generate(prompt: String, params: GenParams): Flow<GenEvent> = flow {
        emit(GenEvent.Error("مدلی نصب نشده است؛ از تب «مدل‌ها» دانلود کن."))
    }

    override fun cancel() = Unit

    override fun unload() = Unit
}

/**
 * Deterministic engine for tests and for the "no model" UX: emits prepared
 * chunks so streaming behaviour can be exercised without native code.
 */
class FakeLlmEngine(
    private val chunks: List<String> = listOf("پاسخ ", "آزمایشی ", "جارو."),
    override val modelId: String = "fake",
    private val chunkDelayMs: Long = 0
) : LlmEngine {
    private var loaded = false
    private val cancelled = AtomicBoolean(false)

    override val isLoaded: Boolean get() = loaded

    override suspend fun load(modelPath: String): Boolean {
        loaded = true
        cancelled.set(false)
        return true
    }

    override fun generate(prompt: String, params: GenParams): Flow<GenEvent> = flow {
        if (!loaded) {
            emit(GenEvent.Error("مدل بارگذاری نشده است"))
            return@flow
        }
        cancelled.set(false)

        val startedAt = System.nanoTime()
        var firstTokenAt = 0L
        var chars = 0

        for (chunk in chunks) {
            if (cancelled.get()) break
            if (chunkDelayMs > 0) delay(chunkDelayMs)
            if (firstTokenAt == 0L) firstTokenAt = System.nanoTime()
            chars += chunk.length
            emit(GenEvent.Token(chunk))
        }

        val endedAt = System.nanoTime()
        val tokenCount = (chars / 4).coerceAtLeast(1)
        val firstAt = firstTokenAt.takeIf { it > 0L } ?: endedAt
        val seconds = ((endedAt - startedAt) / 1_000_000_000.0).coerceAtLeast(0.001)
        emit(
            GenEvent.Done(
                GenStats(
                    ttftMs = (firstAt - startedAt) / 1_000_000,
                    tokenCount = tokenCount,
                    tokensPerSecond = tokenCount / seconds
                )
            )
        )
    }

    override fun cancel() {
        cancelled.set(true)
    }

    override fun unload() {
        loaded = false
    }
}
