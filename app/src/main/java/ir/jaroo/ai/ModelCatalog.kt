package ir.jaroo.ai

/**
 * A downloadable local model with a pinned checksum.
 *
 * [url] and [sha256] are verified values, not placeholders: the Model Hub may
 * only offer models whose bytes can be checked after download.
 */
data class ModelInfo(
    val id: String,
    val displayName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val enabled: Boolean = true,
    val fileName: String = "",
    val license: String = "",
    val homepage: String = "",
    val multimodal: Boolean = false,
    val description: String = ""
) {
    /** File name on disk; derived from the id when the catalog leaves it blank. */
    val effectiveFileName: String
        get() = fileName.ifBlank { "$id.litertlm" }
}

sealed interface DownloadState {
    data class Progress(val bytesRead: Long, val totalBytes: Long) : DownloadState
    data class Completed(val file: java.io.File) : DownloadState
    data class Failed(val message: String) : DownloadState
}

/**
 * Catalog of supported LiteRT-LM models.
 *
 * Both entries are ungated on Hugging Face, so the app can download them
 * without an account, and both are pinned by byte size and SHA-256.
 */
object ModelCatalog {

    val gemma4E2b = ModelInfo(
        id = "gemma-4-e2b-it",
        displayName = "Gemma 4 E2B",
        url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
        sizeBytes = 2_588_147_712L,
        fileName = "gemma-4-E2B-it.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm",
        multimodal = true,
        description = "پیشنهادی · چندمودال (عکس و صدا) · کیفیت بالا"
    )

    val qwen3 = ModelInfo(
        id = "qwen3-0.6b",
        displayName = "Qwen3 0.6B",
        url = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
        sha256 = "c5f39b4191926786c3e6668b62af4d6eb15248dfc7a5348252a9b406f33f2108",
        sizeBytes = 613_722_264L,
        fileName = "Qwen3-0.6B.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/Qwen3-0.6B",
        multimodal = false,
        description = "سبک و سریع · مناسب گوشی کم‌حافظه"
    )

    val default: ModelInfo = gemma4E2b

    val all: List<ModelInfo> = listOf(gemma4E2b, qwen3)

    fun byId(id: String): ModelInfo? = all.firstOrNull { it.id == id }
}
