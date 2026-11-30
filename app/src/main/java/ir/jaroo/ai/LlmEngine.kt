package ir.jaroo.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Abstraction over a local text-generation engine. */
interface LlmEngine {
    val isLoaded: Boolean
    val modelId: String

    suspend fun load(modelPath: String): Boolean
    fun generate(prompt: String, maxTokens: Int = 256): Flow<String>
    fun unload()
}

/**
 * Engine used when no inference backend is bundled. It never pretends to reason;
 * callers fall back to deterministic explanations instead.
 */
class UnavailableLlmEngine(
    override val modelId: String = "none"
) : LlmEngine {
    override val isLoaded: Boolean = false

    override suspend fun load(modelPath: String): Boolean = false

    override fun generate(prompt: String, maxTokens: Int): Flow<String> = flow {
        emit("")
    }

    override fun unload() = Unit
}

/**
 * Deterministic engine for tests and for the "no model" UX: emits prepared
 * chunks so streaming behaviour can be exercised without native code.
 */
class FakeLlmEngine(
    private val chunks: List<String> = listOf("پاسخ ", "آزمایشی ", "جارو."),
    override val modelId: String = "fake"
) : LlmEngine {
    private var loaded = false
    override val isLoaded: Boolean get() = loaded

    override suspend fun load(modelPath: String): Boolean {
        loaded = true
        return true
    }

    override fun generate(prompt: String, maxTokens: Int): Flow<String> = flow {
        if (!loaded) return@flow
        for (chunk in chunks) emit(chunk)
    }

    override fun unload() {
        loaded = false
    }
}