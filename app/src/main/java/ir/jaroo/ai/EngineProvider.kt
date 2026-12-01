package ir.jaroo.ai

import java.io.File

/**
 * Process-wide engine. Only one model is ever resident, so the chat screen, the
 * lab and the model self-test can never load two multi-gigabyte engines at once
 * (which is what got the app killed by the system).
 */
object EngineProvider {

    val engine: LiteRtLlmEngine by lazy { LiteRtLlmEngine() }

    suspend fun ensureLoaded(modelPath: String, vision: Boolean = false): Boolean {
        // The search model and the chat model never share memory.
        if (EmbeddingProvider.engine.isLoaded) EmbeddingProvider.unloadSafely()
        if (vision) return engine.loadWithVision(modelPath)
        if (engine.isLoaded && engine.modelId == File(modelPath).nameWithoutExtension) return true
        return engine.load(modelPath)
    }
}
