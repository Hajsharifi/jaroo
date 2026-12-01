package ir.jaroo.search

import ir.jaroo.data.db.entity.ScannedFile

/** One media item chosen for indexing, with the kind the model will receive. */
data class IndexCandidate(
    val fileId: Long,
    val path: String,
    val name: String,
    val kind: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val modifiedEpochMs: Long,
    val perceptualHash: Long?
)

/** Picks what to index, in the order the user cares about most. */
object IndexPlanner {

    const val KIND_PHOTO = "PHOTO"
    const val KIND_VIDEO = "VIDEO"
    const val KIND_AUDIO = "AUDIO"

    private const val MIN_BYTES = 4L * 1024

    fun kindOf(mimeType: String?): String? = when {
        mimeType == null -> null
        mimeType.startsWith("image/") -> KIND_PHOTO
        mimeType.startsWith("video/") -> KIND_VIDEO
        mimeType.startsWith("audio/") -> KIND_AUDIO
        else -> null
    }

    fun candidates(
        files: List<ScannedFile>,
        alreadyIndexed: Set<String>,
        dedupeByPerceptualHash: Boolean = true
    ): List<IndexCandidate> {
        val usable = files.filter { file ->
            !file.isDeleted &&
                file.sizeBytes >= MIN_BYTES &&
                file.path !in alreadyIndexed &&
                kindOf(file.mimeType) != null
        }

        val deduped = if (!dedupeByPerceptualHash) {
            usable
        } else {
            // Near-identical photos produce near-identical vectors; indexing one
            // copy saves minutes on a phone gallery. Keep the largest copy.
            val bestByHash = HashMap<Long, ScannedFile>()
            val keep = ArrayList<ScannedFile>(usable.size)
            for (file in usable) {
                val hash = file.perceptualHash
                if (hash == null) {
                    keep += file
                    continue
                }
                val previous = bestByHash[hash]
                if (previous == null || file.sizeBytes > previous.sizeBytes) {
                    if (previous != null) keep.remove(previous)
                    bestByHash[hash] = file
                    keep += file
                }
            }
            keep
        }

        val order = mapOf(KIND_PHOTO to 0, KIND_VIDEO to 1, KIND_AUDIO to 2)
        return deduped
            .map { file ->
                IndexCandidate(
                    fileId = file.id,
                    path = file.path,
                    name = file.name,
                    kind = kindOf(file.mimeType)!!,
                    mimeType = file.mimeType,
                    sizeBytes = file.sizeBytes,
                    modifiedEpochMs = file.lastModifiedEpochMs,
                    perceptualHash = file.perceptualHash
                )
            }
            .sortedWith(
                compareBy({ order[it.kind] ?: 9 }, { -it.sizeBytes })
            )
    }
}
