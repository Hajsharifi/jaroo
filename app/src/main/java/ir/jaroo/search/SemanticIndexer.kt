package ir.jaroo.search

import ir.jaroo.ai.MediaEmbedder
import ir.jaroo.data.db.dao.SemanticDao
import ir.jaroo.data.db.entity.SemanticMeta
import ir.jaroo.data.db.entity.SemanticVector
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.util.ImageUtil
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

enum class IndexState { IDLE, LOADING, RUNNING, PAUSED, DONE, ERROR }

data class IndexProgress(
    val state: IndexState = IndexState.IDLE,
    val total: Int = 0,
    val done: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    /** Candidates not attempted in this run; zero when the run took everything. */
    val remaining: Int = 0,
    val currentName: String? = null,
    val message: String? = null
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

data class IndexSummary(
    val added: Int,
    val failed: Int,
    val skipped: Int,
    val total: Int,
    val cancelled: Boolean,
    val lastError: String?,
    /** Candidates still waiting after this run. */
    val remaining: Int = 0
)

/**
 * Builds the search index in the background, one file at a time, and writes each
 * vector as soon as it exists. Stopping (or the phone killing the app) keeps
 * every finished item, so the next run resumes where this one stopped.
 */
class SemanticIndexer(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val semanticDao: SemanticDao,
    private val embedder: MediaEmbedder,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun run(
        modelId: String,
        dimension: Int,
        limit: Int = Int.MAX_VALUE,
        onProgress: suspend (IndexProgress) -> Unit = {}
    ): IndexSummary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runOnIo(modelId, dimension, limit, onProgress)
    }

    private suspend fun runOnIo(
        modelId: String,
        dimension: Int,
        limit: Int,
        onProgress: suspend (IndexProgress) -> Unit
    ): IndexSummary {
        val session = scanRepository.getLatestSession()
            ?: return IndexSummary(0, 0, 0, 0, false, "اول یک اسکن انجام بده تا فایلی برای ایندکس باشد.")

        val meta = semanticDao.meta()
        if (meta?.modelId?.let { it != modelId } == true && semanticDao.count() > 0) {
            // Vectors from another model share space with nothing useful.
            semanticDao.clear()
        } else if (meta != null && meta.dimension != dimension && semanticDao.count() > 0) {
            // A different truncation width cannot be compared with the old
            // vectors, so the index is rebuilt at the new quality.
            semanticDao.clear()
        }

        // Semantic search is photos-only; drop vectors left by older versions.
        runCatching { semanticDao.deleteNonPhoto() }

        val files = fileRepository.getAllFilesBySession(session.id)
        val indexed = semanticDao.indexedItems(modelId)
            .associate { it.path to (it.modifiedEpochMs to it.sizeBytes) }
        val allCandidates = IndexPlanner.candidates(files, indexed)
        val effectiveLimit = if (limit <= 0) Int.MAX_VALUE else limit
        val candidates = allCandidates.take(effectiveLimit)
        val remaining = (allCandidates.size - candidates.size).coerceAtLeast(0)
        val alreadyDone = indexed.size

        var done = 0
        var failed = 0
        var skipped = 0
        var lastError: String? = null
        var cancelled = false

        onProgress(
            IndexProgress(
                state = IndexState.RUNNING,
                total = candidates.size,
                done = 0,
                remaining = remaining,
                message = if (candidates.isEmpty() && alreadyDone > 0) {
                    "همهٔ فایل‌ها از قبل ایندکس شده‌اند."
                } else null
            )
        )

        for (candidate in candidates) {
            // Cancellation is the caller's decision; let it propagate.
            currentCoroutineContext().ensureActive()

            if (!embedder.isReady) {
                lastError = "موتور جست‌وجو بسته شد؛ ایندکس را دوباره شروع کن."
                cancelled = true
                break
            }

            onProgress(
                IndexProgress(
                    state = IndexState.RUNNING,
                    total = candidates.size,
                    done = done,
                    failed = failed,
                    skipped = skipped,
                    remaining = remaining,
                    currentName = candidate.name
                )
            )

            val vector = try {
                embed(candidate)
            } catch (t: Throwable) {
                lastError = "${candidate.name}: ${t.message ?: t.javaClass.simpleName}"
                null
            }

            if (vector == null) {
                if (candidate.kind == IndexPlanner.KIND_PHOTO) failed++ else skipped++
                if (lastError == null) {
                    lastError = embedder.lastError?.let { "${candidate.name}: $it" }
                        ?: "${candidate.name}: بردار ساخته نشد"
                }
            } else {
                semanticDao.upsert(
                    SemanticVector(
                        fileId = candidate.fileId,
                        path = candidate.path,
                        name = candidate.name,
                        kind = candidate.kind,
                        mimeType = candidate.mimeType,
                        sizeBytes = candidate.sizeBytes,
                        modifiedEpochMs = candidate.modifiedEpochMs,
                        vector = VectorCodec.encode(vector),
                        modelId = modelId,
                        indexedAt = clock()
                    )
                )
                done++
            }
        }

        runCatching { semanticDao.pruneMissing() }
        runCatching {
            semanticDao.upsertMeta(
                SemanticMeta(
                    modelId = modelId,
                    dimension = dimension,
                    updatedAt = clock()
                )
            )
        }

        val finalState = when {
            cancelled -> IndexState.PAUSED
            failed > 0 && done == 0 -> IndexState.ERROR
            else -> IndexState.DONE
        }
        val summary = IndexSummary(
            added = done,
            failed = failed,
            skipped = skipped,
            total = candidates.size,
            cancelled = cancelled,
            lastError = lastError,
            remaining = remaining
        )

        onProgress(
            IndexProgress(
                state = finalState,
                total = candidates.size,
                done = done,
                failed = failed,
                skipped = skipped,
                remaining = remaining,
                message = buildMessage(summary, alreadyDone)
            )
        )
        return summary
    }

    private suspend fun embed(candidate: IndexCandidate): FloatArray? {
        return when (candidate.kind) {
            IndexPlanner.KIND_PHOTO -> {
                val bytes = ImageUtil.downscaleFile(candidate.path) ?: return null
                embedder.embedImage(bytes)
            }

            IndexPlanner.KIND_VIDEO -> {
                val frame = VideoSampler.frameJpeg(candidate.path)
                if (frame == null) null else embedder.embedImage(frame)
            }

            IndexPlanner.KIND_AUDIO -> {
                val audio = AudioSampler.sampleWav(candidate.path)
                if (audio == null) null else embedder.embedAudio(audio)
            }

            else -> null
        }
    }

    private fun buildMessage(summary: IndexSummary, alreadyDone: Int): String = when {
        summary.total == 0 -> "چیز تازه‌ای برای ایندکس نبود."
        summary.cancelled -> "ایندکس متوقف شد؛ ${summary.added} مورد این بار اضافه شد."
        summary.failed > 0 && summary.added == 0 ->
            "هیچ موردی ایندکس نشد. ${summary.lastError ?: ""}".trim()
        summary.failed > 0 ->
            "${summary.added} مورد ایندکس شد، ${summary.failed} مورد خوانده نشد."
        else -> "${summary.added} مورد به ایندکس اضافه شد. " +
            "در کل ${alreadyDone + summary.added} مورد آمادهٔ جست‌وجو است."
    }
}
