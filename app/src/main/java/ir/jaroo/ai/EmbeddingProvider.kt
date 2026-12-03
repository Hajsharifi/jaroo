package ir.jaroo.ai

import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

/** The three embedding operations the indexer and search screen need. */
interface MediaEmbedder {
    val lastError: String?
    val isReady: Boolean
    suspend fun embedText(text: String): FloatArray?
    suspend fun embedImage(imageBytes: ByteArray): FloatArray?
    suspend fun embedAudio(audioBytes: ByteArray): FloatArray?
}

/**
 * On-device embedding engine backed by LiteRT-LM.
 *
 * Only one heavy engine may be resident at a time on a phone, so loading this
 * one unloads the chat engine via [EngineProvider]. All native calls are
 * serialised: embedding is called from the indexer on a worker thread while the
 * search box may already be asking for a query vector.
 */
class LiteRtEmbeddingEngine(
    private val threadCount: Int = 4,
    private val maxInputLength: Int = 1024,
    initialOutputSize: Int = 256,
    private val log: (String) -> Unit = { Log.d(TAG, it) }
) : MediaEmbedder {

    private var engine: EmbeddingEngine? = null
    private val opMutex = Mutex()

    /**
     * Matryoshka truncation size. 256 is the fast default; 768 keeps the
     * model's full width at roughly three times the index size.
     */
    var outputSize: Int = initialOutputSize
        private set

    fun setOutputSize(size: Int) {
        outputSize = size.coerceIn(64, 2048)
    }

    var modelId: String = ""
        private set

    var isLoaded: Boolean = false
        private set

    override val isReady: Boolean
        get() = isLoaded

    /** Human-readable reason the last load or embedding attempt failed. */
    override var lastError: String? = null
        private set

    var backendName: String? = null
        private set

    suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        // A chat answer may still be streaming; stop it and wait before the
        // embedding model tries to take the same memory.
        if (EngineProvider.engine.isLoaded) {
            EngineProvider.engine.unloadSafely()
        }
        opMutex.withLock { loadLocked(modelPath) }
    }

    private fun loadLocked(modelPath: String): Boolean {
        lastError = null
        val file = File(modelPath)
        val id = file.nameWithoutExtension
        if (isLoaded && modelId == id) return true
        unloadInternal()

        if (!file.isFile || file.length() == 0L) {
            lastError = "فایل مدل جست‌وجو پیدا نشد: ${file.name}"
            return false
        }

        // The chat engine was already released by [load]; nothing to do here.

        val attempts = listOf(
            "CPU" to Backend.CPU(threadCount = threadCount),
            "CPU-2" to Backend.CPU(threadCount = 2),
            "CPU-default" to Backend.CPU()
        )
        val failures = mutableListOf<String>()
        for ((label, backend) in attempts) {
            var created: EmbeddingEngine? = null
            try {
                created = EmbeddingEngine(
                    EmbeddingEngineConfig(
                        modelPath = modelPath,
                        backend = backend,
                        visionBackend = backend,
                        audioBackend = backend,
                        cacheDir = null,
                        modelFd = null,
                        maxInputLength = maxInputLength,
                        visionTokensPerImage = null,
                        activationDataType = null
                    )
                )
                created.initialize()
                engine = created
                isLoaded = true
                modelId = id
                backendName = label
                log("embedding model ready on $label")
                return true
            } catch (t: Throwable) {
                failures += "$label: ${t.javaClass.simpleName}${t.message?.let { " — $it" } ?: ""}"
                runCatching { created?.close() }
                log("embedding init failed on $label: ${t.message}")
            }
        }

        lastError = failures.joinToString(" | ").ifBlank { "راه‌اندازی موتور جست‌وجو ناموفق بود" }
        return false
    }

    override suspend fun embedText(text: String): FloatArray? =
        embed(listOf(InputData.Text(text)))

    override suspend fun embedImage(imageBytes: ByteArray): FloatArray? =
        embed(listOf(InputData.Image(imageBytes)))

    override suspend fun embedAudio(audioBytes: ByteArray): FloatArray? =
        embed(listOf(InputData.Audio(audioBytes)))

    private suspend fun embed(inputs: List<InputData>): FloatArray? = withContext(Dispatchers.IO) {
        opMutex.withLock {
            val current = engine
            if (current == null || !isLoaded) {
                lastError = "موتور جست‌وجو بارگذاری نشده است."
                return@withLock null
            }
            try {
                val response = current.computeEmbedding(
                    inputs,
                    EmbeddingOptions(
                        normalize = true,
                        insertSpecialTokens = true,
                        outputSize = outputSize
                    )
                )
                response.embedding.takeIf { it.isNotEmpty() }
            } catch (t: Throwable) {
                lastError = "${t.javaClass.simpleName}${t.message?.let { " — $it" } ?: ""}"
                log("embedding failed: $lastError")
                null
            }
        }
    }

    fun unload() {
        unloadInternal()
    }

    /**
     * Unloads only after the current embedding call finishes. Closing the
     * native engine underneath a running call is what used to kill the process.
     */
    suspend fun unloadSafely() = withContext(Dispatchers.IO) {
        opMutex.withLock { unloadInternal() }
    }

    private fun unloadInternal() {
        runCatching { engine?.close() }
        engine = null
        isLoaded = false
        modelId = ""
        backendName = null
        lastError = null
    }

    private companion object {
        const val TAG = "JarooEmbedding"
    }
}

/**
 * Process-wide embedding engine plus the small amount of maths the search
 * screen needs. Kept separate from [EngineProvider] so the two heavy engines
 * can enforce "one at a time" without either owning the other.
 */
object EmbeddingProvider {

    val engine: LiteRtEmbeddingEngine by lazy { LiteRtEmbeddingEngine() }

    suspend fun ensureLoaded(modelPath: String): Boolean {
        if (engine.isLoaded && engine.modelId == File(modelPath).nameWithoutExtension) return true
        return engine.load(modelPath)
    }

    fun unload() = engine.unload()

    suspend fun unloadSafely() = engine.unloadSafely()

    /** Releases the chat engine so an embedding model fits in memory. */
    fun releaseChatEngine() = runCatching { EngineProvider.engine.unload() }
}

/** Cosine similarity for already-normalised vectors; safe on empty input. */
fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    val size = minOf(a.size, b.size)
    if (size == 0) return 0f
    var dot = 0.0
    var na = 0.0
    var nb = 0.0
    for (i in 0 until size) {
        dot += a[i] * b[i]
        na += a[i] * a[i]
        nb += b[i] * b[i]
    }
    if (na <= 0.0 || nb <= 0.0) return 0f
    return (dot / (sqrt(na) * sqrt(nb))).toFloat()
}
