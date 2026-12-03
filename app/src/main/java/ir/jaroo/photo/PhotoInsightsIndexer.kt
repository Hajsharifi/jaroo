package ir.jaroo.photo

import ir.jaroo.data.db.dao.PhotoMetadataDao
import ir.jaroo.data.db.entity.PhotoMetadata
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.search.IndexState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class PhotoInsightsProgress(
    val state: IndexState = IndexState.RUNNING,
    val total: Int = 0,
    val done: Int = 0,
    val failed: Int = 0,
    val currentName: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

data class PhotoInsightsSummary(
    val added: Int,
    val skipped: Int,
    val failed: Int,
    val total: Int,
    val cancelled: Boolean
)

/**
 * Builds the per-photo metadata used by colour, location, source and quality
 * filters. It is separate from the main scan so a slow EXIF/bitmap pass never
 * delays the storage report.
 */
class PhotoInsightsIndexer(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val metadataDao: PhotoMetadataDao,
    private val extractor: PhotoInsightsExtractor,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun run(
        limit: Int = Int.MAX_VALUE,
        onProgress: suspend (PhotoInsightsProgress) -> Unit = {}
    ): PhotoInsightsSummary = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val session = scanRepository.getLatestSession()
            ?: return@withContext PhotoInsightsSummary(0, 0, 0, 0, false)

        val photos = fileRepository.getAllFilesBySession(session.id)
            .filter { it.kind == "PHOTO" || it.mimeType?.startsWith("image/") == true }
        val existing = metadataDao.all().associateBy { it.path }
        val candidates = photos.filter { file ->
            val meta = existing[file.path]
            meta == null ||
                meta.sizeBytes != file.sizeBytes ||
                meta.modifiedEpochMs != file.lastModifiedEpochMs
        }.take(if (limit <= 0) Int.MAX_VALUE else limit)

        var done = 0
        var failed = 0
        var cancelled = false
        onProgress(PhotoInsightsProgress(total = candidates.size, done = 0))

        for (file in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val insights = extractor.extract(file)
                metadataDao.upsert(
                    PhotoMetadata(
                        path = file.path,
                        dominantColors = DominantColors.encode(insights.dominantColors),
                        latitude = insights.latitude,
                        longitude = insights.longitude,
                        source = insights.source.name,
                        qualityScore = insights.qualityScore,
                        cameraMake = insights.cameraMake,
                        sizeBytes = file.sizeBytes,
                        modifiedEpochMs = file.lastModifiedEpochMs,
                        updatedAt = clock()
                    )
                )
                done++
            } catch (t: Throwable) {
                failed++
            }
            onProgress(
                PhotoInsightsProgress(
                    total = candidates.size,
                    done = done,
                    failed = failed,
                    currentName = file.name
                )
            )
        }

        PhotoInsightsSummary(
            added = done,
            skipped = photos.size - candidates.size,
            failed = failed,
            total = candidates.size,
            cancelled = cancelled
        )
    }
}
