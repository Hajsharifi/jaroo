package ir.jaroo.photo

import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.dao.PhotoTagDao
import ir.jaroo.data.db.entity.PhotoTag
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.search.IndexState
import ir.jaroo.search.ZeroShotTagger
import ir.jaroo.util.ImageUtil
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class PhotoTaggingProgress(
    val state: IndexState = IndexState.RUNNING,
    val total: Int = 0,
    val done: Int = 0,
    val failed: Int = 0,
    val currentName: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

data class PhotoTaggingSummary(
    val tagged: Int,
    val failed: Int,
    val total: Int,
    val cancelled: Boolean
)

/**
 * Zero-shot photo labels using the existing multimodal embedding model. The
 * English prompts are embedded once; the Persian label is what the user sees.
 */
class PhotoTaggingIndexer(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val tagDao: PhotoTagDao,
    private val embedder: MediaEmbedder,
    private val labels: Map<String, String> = DEFAULT_LABELS,
    private val threshold: Float = 0.18f,
    private val maxTags: Int = 4,
    private val imageBytes: (String) -> ByteArray? = { ImageUtil.downscaleFile(it) }
) {

    suspend fun run(
        limit: Int = Int.MAX_VALUE,
        onProgress: suspend (PhotoTaggingProgress) -> Unit = {}
    ): PhotoTaggingSummary = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val session = scanRepository.getLatestSession()
            ?: return@withContext PhotoTaggingSummary(0, 0, 0, false)

        val photos = fileRepository.getAllFilesBySession(session.id)
            .filter { it.kind == "PHOTO" || it.mimeType?.startsWith("image/") == true }
        val candidates = photos.take(if (limit <= 0) Int.MAX_VALUE else limit)

        val labelVectors = labels.mapNotNull { (prompt, tag) ->
            embedder.embedText(prompt)?.let { tag to it }
        }.toMap()
        if (labelVectors.isEmpty()) {
            return@withContext PhotoTaggingSummary(0, 0, candidates.size, false)
        }

        var done = 0
        var failed = 0
        onProgress(PhotoTaggingProgress(total = candidates.size, done = 0))

        for (file in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val bytes = imageBytes(file.path)
                val vector = bytes?.let { embedder.embedImage(it) }
                if (vector == null) {
                    failed++
                } else {
                    val tags = ZeroShotTagger.rank(vector, labelVectors, threshold, maxTags)
                    tagDao.deleteForPath(file.path)
                    if (tags.isNotEmpty()) {
                        tagDao.upsertAll(
                            tags.map { PhotoTag(file.path, it.tag, it.score) }
                        )
                    }
                    done++
                }
            } catch (t: Throwable) {
                failed++
            }
            onProgress(
                PhotoTaggingProgress(
                    total = candidates.size,
                    done = done,
                    failed = failed,
                    currentName = file.name
                )
            )
        }

        PhotoTaggingSummary(
            tagged = done,
            failed = failed,
            total = candidates.size,
            cancelled = false
        )
    }

    companion object {
        val DEFAULT_LABELS: Map<String, String> = linkedMapOf(
            "a photo of a beach or the sea" to "ساحل",
            "a photo of food or a meal" to "غذا",
            "a photo of a pet or an animal" to "حیوان",
            "a screenshot of a phone screen" to "اسکرین‌شات",
            "a photo of a document, receipt or paper" to "سند",
            "a photo of nature or a landscape" to "طبیعت",
            "a photo of a city, street or building" to "شهر",
            "a portrait photo of a person" to "پرتره",
            "a photo of a car or vehicle" to "ماشین",
            "a photo of a flower or plant" to "گل",
            "a photo of the night sky" to "شب",
            "a photo of a sunset or sunrise" to "غروب"
        )
    }
}
