package ir.jaroo.scan.metadata

/** Basic metadata we care about for a scanned file. */
data class FileMeta(
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val mimeType: String? = null
)

/** Reads media metadata for a file. Implementations may use MediaStore or MediaMetadataRetriever. */
interface MediaMetadataReader {
    suspend fun read(path: String): FileMeta?
}

/** Total / free / used bytes for the shared storage volume. */
data class StorageSummary(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)

    /** Used space as a fraction of total (0.0 .. 1.0). */
    val usedFraction: Double
        get() = if (totalBytes <= 0) 0.0 else usedBytes.toDouble() / totalBytes
}

/** Provides current storage statistics. */
interface StorageStatsProvider {
    fun read(): StorageSummary
}