package ir.jaroo.ai

/** What a catalog entry is for: writing answers, or turning media into vectors. */
enum class ModelPurpose { CHAT, EMBEDDING }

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
    val description: String = "",
    val purpose: ModelPurpose = ModelPurpose.CHAT,
    /** Rough RAM the model needs once loaded, in gigabytes. 0 means "unknown". */
    val requiredRamGb: Int = 0,
    val recommended: Boolean = false,
    /** True when the embedding model can also embed audio. */
    val supportsAudio: Boolean = false
) {
    /** File name on disk; derived from the id when the catalog leaves it blank. */
    val effectiveFileName: String
        get() = fileName.ifBlank { "$id.litertlm" }

    val isEmbedding: Boolean
        get() = purpose == ModelPurpose.EMBEDDING
}

sealed interface DownloadState {
    data class Progress(val bytesRead: Long, val totalBytes: Long) : DownloadState
    /** The bytes are complete; SHA-256 is being checked. */
    data class Verifying(val bytesRead: Long, val totalBytes: Long) : DownloadState
    data class Completed(val file: java.io.File) : DownloadState
    data class Failed(val message: String) : DownloadState
}

/**
 * Catalog of supported LiteRT-LM models.
 *
 * Every entry is ungated on Hugging Face, so the app can download it without an
 * account, and every entry is pinned by byte size and SHA-256 of the exact
 * file. Sizes and hashes were read from the Hugging Face file headers.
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
        description = "پیشنهادی · چندمودال (عکس و صدا) · کیفیت بالا",
        requiredRamGb = 6,
        recommended = true
    )

    val gemma4E4b = ModelInfo(
        id = "gemma-4-e4b-it",
        displayName = "Gemma 4 E4B",
        url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
        sha256 = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        sizeBytes = 3_659_530_240L,
        fileName = "gemma-4-E4B-it.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm",
        multimodal = true,
        description = "بالاترین کیفیت · چندمودال · سنگین (فقط گوشی ۱۲ گیگ)",
        requiredRamGb = 12
    )

    val qwen35 = ModelInfo(
        id = "qwen3.5-4b",
        displayName = "Qwen3.5 4B",
        url = "https://huggingface.co/litert-community/Qwen3.5-4B/resolve/main/Qwen3.5-4B_mixed_int4.litertlm",
        sha256 = "878e5d1926ecc4930e24c62de43a7038edeeb0c57446231086b139892984a5fd",
        sizeBytes = 2_754_166_784L,
        fileName = "Qwen3.5-4B_mixed_int4.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/Qwen3.5-4B",
        multimodal = false,
        description = "مدل تازه و قوی · متن‌محور · حجم نزدیک به پیش‌فرض",
        requiredRamGb = 8
    )

    val lfm3 = ModelInfo(
        id = "lfm3-1.7b",
        displayName = "LFM3 1.7B",
        url = "https://huggingface.co/litert-community/LFM3-1.7B-LiteRT/resolve/main/LFM3-1.7B_mixed_int4_ekv2048.litertlm",
        sha256 = "0400d8ffdb00e4bbe1209120e2c7baf05322a8c900839b0a94cc28f599011196",
        sizeBytes = 1_441_620_928L,
        fileName = "LFM3-1.7B_mixed_int4_ekv2048.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/LFM3-1.7B-LiteRT",
        multimodal = false,
        description = "سریع و سبک · مناسب گوشی ۶ تا ۸ گیگ",
        requiredRamGb = 6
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
        description = "سبک و سریع · مناسب گوشی کم‌حافظه",
        requiredRamGb = 4
    )

    /**
     * One model that maps Persian text, photos, video frames and audio clips
     * into the same 768-dimensional space, so the search box can match any of
     * them. The audio encoder is what makes music searchable by mood.
     */
    val embeddingGemma = ModelInfo(
        id = "embeddinggemma-2-740m",
        displayName = "EmbeddingGemma 2 (جست‌وجو)",
        url = "https://huggingface.co/litert-community/embeddinggemma-2-740m-litert-lm/resolve/main/embeddinggemma-2-740m.litertlm",
        sha256 = "e7a8a2204b91e0f96e92960e84a09a89212e1633dcb7575a9bf3378b4df77f4c",
        sizeBytes = 484_622_336L,
        fileName = "embeddinggemma-2-740m.litertlm",
        license = "Apache-2.0",
        homepage = "https://huggingface.co/litert-community/embeddinggemma-2-740m-litert-lm",
        multimodal = true,
        description = "برای جست‌وجوی معنایی · متن، عکس و صدا · بردار ۷۶۸بعدی",
        purpose = ModelPurpose.EMBEDDING,
        requiredRamGb = 4,
        supportsAudio = true
    )

    val default: ModelInfo = gemma4E2b
    val defaultEmbedding: ModelInfo = embeddingGemma

    val chatModels: List<ModelInfo> =
        listOf(gemma4E2b, gemma4E4b, qwen35, lfm3, qwen3)

    val embeddingModels: List<ModelInfo> = listOf(embeddingGemma)

    val all: List<ModelInfo> = chatModels + embeddingModels

    fun byId(id: String): ModelInfo? = all.firstOrNull { it.id == id }

    fun chatModelById(id: String): ModelInfo? = chatModels.firstOrNull { it.id == id }
}
