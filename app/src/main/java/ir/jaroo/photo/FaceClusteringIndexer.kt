package ir.jaroo.photo

import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.dao.FaceSampleDao
import ir.jaroo.data.db.entity.FaceSample
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.search.IndexState
import ir.jaroo.search.VectorCodec
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class FaceProgress(
    val state: IndexState = IndexState.RUNNING,
    val total: Int = 0,
    val done: Int = 0,
    val faces: Int = 0,
    val currentName: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

data class FaceSummary(
    val photos: Int,
    val faces: Int,
    val clusters: Int,
    val failed: Int
)

/**
 * Detects faces, embeds each crop, then groups the embeddings. Everything is
 * local; the user can delete all samples from the screen.
 */
class FaceClusteringIndexer(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val faceDao: FaceSampleDao,
    private val detector: FaceDetectorProvider,
    private val embedder: MediaEmbedder,
    private val clusterer: (List<FaceSample>) -> Map<Long, Int> = { FaceClusterer.cluster(it) }
) {

    suspend fun run(
        limit: Int = Int.MAX_VALUE,
        onProgress: suspend (FaceProgress) -> Unit = {}
    ): FaceSummary = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val session = scanRepository.getLatestSession()
            ?: return@withContext FaceSummary(0, 0, 0, 0)

        val photos = fileRepository.getAllFilesBySession(session.id)
            .filter { it.kind == "PHOTO" || it.mimeType?.startsWith("image/") == true }
        val candidates = photos.take(if (limit <= 0) Int.MAX_VALUE else limit)

        var done = 0
        var faces = 0
        var failed = 0
        onProgress(FaceProgress(total = candidates.size, done = 0))

        for (photo in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val detected = detector.detect(photo.path)
                val samples = detected.mapIndexedNotNull { index, face ->
                    val vector = embedder.embedImage(face.cropJpeg)
                        ?: return@mapIndexedNotNull null
                    FaceSample(
                        path = photo.path,
                        faceIndex = index,
                        vector = VectorCodec.encode(vector),
                        x = face.x,
                        y = face.y,
                        width = face.width,
                        height = face.height
                    )
                }
                faceDao.deleteByPath(photo.path)
                if (samples.isNotEmpty()) faceDao.upsertAll(samples)
                faces += samples.size
                done++
            } catch (t: Throwable) {
                failed++
            }
            onProgress(
                FaceProgress(
                    total = candidates.size,
                    done = done,
                    faces = faces,
                    currentName = photo.name
                )
            )
        }

        val all = faceDao.all()
        val assignment = clusterer(all)
        assignment.forEach { (id, cluster) -> faceDao.setCluster(id, cluster) }
        val clusters = assignment.values.toSet().size

        FaceSummary(
            photos = done,
            faces = faces,
            clusters = clusters,
            failed = failed
        )
    }
}
