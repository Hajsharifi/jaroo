package ir.jaroo.ai

/** A downloadable local model. */
data class ModelInfo(
    val id: String,
    val displayName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val enabled: Boolean = true
)

sealed interface DownloadState {
    data class Progress(val bytesRead: Long, val totalBytes: Long) : DownloadState
    data class Completed(val file: java.io.File) : DownloadState
    data class Failed(val message: String) : DownloadState
}

/**
 * Catalog of supported local models.
 *
 * The default entry is a documented placeholder: downloading is disabled until
 * a checksum is pinned, but side-loading a GGUF from storage always works.
 */
object ModelCatalog {
    val default = ModelInfo(
        id = "gemma-3-1b-it-q4",
        displayName = "Gemma 3 1B (Q4_K_M)",
        url = "",
        sha256 = "",
        sizeBytes = 700L * 1024 * 1024,
        enabled = false
    )

    val all = listOf(default)
}