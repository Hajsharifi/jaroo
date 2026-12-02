package ir.jaroo.ai

import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import java.io.File

/**
 * Owns the model directory: which models are installed, which one is active,
 * and the free-space guard around downloads. The download itself stays in
 * [ModelManager] so it can be tested against a mock server.
 */
class ModelStore(
    modelsDir: File,
    private val settings: SettingsRepository,
    private val manager: ModelManager = ModelManager(modelsDir),
    private val freeSpaceBytes: () -> Long = { modelsDir.usableSpace }
) {

    init {
        modelsDir.mkdirs()
    }

    fun isInstalled(info: ModelInfo): Boolean = manager.isInstalled(info.id)

    fun installed(): List<ModelInfo> = ModelCatalog.all.filter { isInstalled(it) }

    fun partialBytes(info: ModelInfo): Long = manager.partialBytes(info)

    fun file(info: ModelInfo): File = manager.modelFile(info)

    fun download(info: ModelInfo): Flow<DownloadState> {
        val needed = info.sizeBytes - manager.partialBytes(info)
        if (needed > freeSpaceBytes()) {
            val neededMb = needed / (1024 * 1024)
            return flowOf(
                DownloadState.Failed(
                    "فضای آزاد کافی نیست؛ حداقل $neededMb مگابایت لازم است."
                )
            )
        }
        return manager.download(info)
    }

    suspend fun activate(info: ModelInfo) {
        // The assistant and the search index have separate models on purpose;
        // an embedding model can never become the chat model.
        if (info.isEmbedding) return
        settings.setActiveModelId(info.id)
    }

    suspend fun delete(info: ModelInfo): Boolean {
        if (settings.activeModelId.first() == info.id) {
            settings.setActiveModelId("")
        }
        return manager.delete(info.id)
    }

    suspend fun activeModel(): ModelInfo? = ModelCatalog.byId(settings.activeModelId.first())
}
