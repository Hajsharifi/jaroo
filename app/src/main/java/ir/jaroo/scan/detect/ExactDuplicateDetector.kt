package ir.jaroo.scan.detect

import ir.jaroo.scan.RawFile
import ir.jaroo.scan.hash.FileHasher
import java.io.File

/** A set of files whose full content hash is identical. */
data class DetectedDuplicateGroup(
    val hashFull: String,
    val files: List<RawFile>
) {
    val totalSizeBytes: Long get() = files.sumOf { it.sizeBytes }

    /** Space that would be freed by keeping one copy. */
    val wastedBytes: Long get() = totalSizeBytes - (files.firstOrNull()?.sizeBytes ?: 0L)
}

/**
 * Finds byte-for-byte duplicate files in three passes:
 * 1. group by size (unique sizes cannot be duplicates),
 * 2. within size groups, group by hash of the first 64KB,
 * 3. within those groups, compare full SHA-256.
 */
class ExactDuplicateDetector(
    private val hasher: FileHasherWrapper = DefaultFileHasherWrapper
) {
    fun find(files: List<RawFile>, minSizeBytes: Long): List<DetectedDuplicateGroup> {
        val candidates = files.filter { it.sizeBytes >= minSizeBytes }
        if (candidates.size < 2) return emptyList()

        val bySize = candidates.groupBy { it.sizeBytes }
        val result = mutableListOf<DetectedDuplicateGroup>()

        for ((_, sameSize) in bySize) {
            if (sameSize.size < 2) continue
            val byPartial = sameSize.groupBy { hasher.partialHash(File(it.path)) }
            for ((_, samePartial) in byPartial) {
                if (samePartial.size < 2) continue
                val byFull = samePartial.groupBy { hasher.fullHash(File(it.path)) }
                for ((fullHash, sameFull) in byFull) {
                    if (sameFull.size >= 2) {
                        result.add(DetectedDuplicateGroup(hashFull = fullHash, files = sameFull))
                    }
                }
            }
        }
        return result
    }

    /**
     * Same grouping logic as [find], but uses already-computed full hashes.
     * This avoids re-reading files that the coordinator hashed during enrichment.
     */
    fun findWithHashes(
        files: List<RawFile>,
        fullHashes: Map<String, String>,
        minSizeBytes: Long
    ): List<DetectedDuplicateGroup> {
        val candidates = files.filter { it.sizeBytes >= minSizeBytes && fullHashes.containsKey(it.path) }
        if (candidates.size < 2) return emptyList()

        return candidates
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }
            .flatMap { sameSize -> sameSize.groupBy { fullHashes.getValue(it.path) }.values }
            .filter { it.size >= 2 }
            .map { group -> DetectedDuplicateGroup(hashFull = fullHashes.getValue(group.first().path), files = group) }
    }
}

/** Small indirection so tests and the scanner can share the same hasher. */
interface FileHasherWrapper {
    fun partialHash(file: File): String
    fun fullHash(file: File): String

    /**
     * Cancellable variants. The default ignores cancellation so existing test
     * doubles keep working; the real wrapper honours it mid-file.
     */
    fun partialHash(file: File, isCancelled: () -> Boolean): String = partialHash(file)
    fun fullHash(file: File, isCancelled: () -> Boolean): String = fullHash(file)
}

object DefaultFileHasherWrapper : FileHasherWrapper {
    override fun partialHash(file: File): String = FileHasher.partialHash(file)
    override fun fullHash(file: File): String = FileHasher.fullHash(file)
    override fun partialHash(file: File, isCancelled: () -> Boolean): String =
        FileHasher.partialHash(file, isCancelled = isCancelled)

    override fun fullHash(file: File, isCancelled: () -> Boolean): String =
        FileHasher.fullHash(file, isCancelled = isCancelled)
}