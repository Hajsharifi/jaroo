package ir.jaroo.scan

import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.DefaultFileHasherWrapper
import ir.jaroo.scan.detect.DetectedDuplicateGroup
import ir.jaroo.scan.detect.ExactDuplicateDetector
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.scan.detect.FileHasherWrapper
import ir.jaroo.scan.detect.HeuristicTaggers
import ir.jaroo.scan.detect.PerceptualHash
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.FileMeta
import ir.jaroo.scan.metadata.MediaMetadataReader
import java.io.File

/**
 * Orchestrates a full scan: enumerate, enrich, hash, tag, and persist.
 *
 * Results are written incrementally, so cancelling keeps everything found so
 * far. Re-running with the same session reuses hashes for files whose
 * path+size+mtime did not change.
 */
class ScanCoordinator(
    private val enumerator: FileEnumerator,
    private val config: ScanConfig,
    private val tagConfig: TagConfig,
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val metadataReader: MediaMetadataReader,
    private val hasher: FileHasherWrapper = DefaultFileHasherWrapper,
    private val clock: () -> Long = System::currentTimeMillis,
    private val isCancelled: () -> Boolean = { false },
    private val progressEvery: Int = 25
) {

    suspend fun scan(
        sessionId: Long,
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanResult {
        val startedAt = clock()
        seedCategories()
        val existing = fileRepository
            .getAllFilesBySession(sessionId)
            .associateBy { it.path }

        var filesSeen = 0
        var bytesScanned = 0L
        var errors = 0
        var cancelled = false

        val enriched = mutableListOf<EnrichedFile>()
        val seenPaths = mutableSetOf<String>()

        for (raw in enumerator.enumerate()) {
            if (isCancelled()) {
                cancelled = true
                break
            }

            seenPaths += raw.path
            try {
                val stored = existing[raw.path]
                val unchanged = stored != null &&
                    stored.sizeBytes == raw.sizeBytes &&
                    stored.lastModifiedEpochMs == raw.lastModifiedEpochMs

                val meta = if (unchanged) stored?.toFileMeta() else readMetadata(raw)

                val hashFull: String
                val hashPrefix: String
                if (unchanged && stored?.hashFull != null && stored.hashPrefix != null) {
                    hashFull = stored.hashFull
                    hashPrefix = stored.hashPrefix
                } else {
                    val file = File(raw.path)
                    hashPrefix = hasher.partialHash(file)
                    hashFull = hasher.fullHash(file)
                }

                enriched += EnrichedFile(
                    raw = raw,
                    meta = meta,
                    hashFull = hashFull,
                    hashPrefix = hashPrefix,
                    id = stored?.id
                )
            } catch (t: Throwable) {
                errors++
            }

            filesSeen++
            bytesScanned += raw.sizeBytes
            if (progressEvery > 0 && filesSeen % progressEvery == 0) {
                onProgress(ScanProgress(filesSeen, bytesScanned, raw.path))
            }
        }

        // Persist files and detect duplicates (duplicates only over what we saw).
        val duplicates = try {
            ExactDuplicateDetector(hasher).findWithHashes(
                files = enriched.map { it.raw },
                fullHashes = enriched.associate { it.raw.path to it.hashFull },
                minSizeBytes = config.minFileSizeBytes
            )
        } catch (t: Throwable) {
            errors++
            emptyList()
        }

        val duplicatePaths = duplicates.flatMap { it.files }.map { it.path }.toSet()

        for (item in enriched) {
            val stored = existing[item.raw.path]
            val tags = HeuristicTaggers.tagsFor(
                file = item.raw,
                meta = item.meta,
                nowMs = clock(),
                config = tagConfig,
                installedPackages = emptySet()
            ).toMutableSet()

            if (item.raw.path in duplicatePaths) {
                tags += FileCategory.DUPLICATE_EXACT
            }

            val entity = ScannedFile(
                id = stored?.id ?: 0,
                path = item.raw.path,
                name = item.raw.name,
                sizeBytes = item.raw.sizeBytes,
                lastModifiedEpochMs = item.raw.lastModifiedEpochMs,
                mimeType = item.meta?.mimeType,
                width = item.meta?.width,
                height = item.meta?.height,
                durationMs = item.meta?.durationMs,
                hashPrefix = item.hashPrefix,
                hashFull = item.hashFull,
                scanSessionId = sessionId
            )

            val fileId = if (stored == null) {
                fileRepository.insertFile(entity)
            } else {
                fileRepository.updateFile(entity)
                stored.id
            }

            fileRepository.setTagRefs(fileId, tags.map { it.name }.toSet())
        }

        // Mark files that no longer exist on disk.
        for ((path, stored) in existing) {
            if (path !in seenPaths) {
                fileRepository.markFileDeleted(stored.id, clock())
            }
        }

        // Replace duplicate groups for this session.
        scanRepository.deleteDuplicateGroupsBySession(sessionId)
        val groups = duplicates.mapNotNull { group ->
            val representative = fileRepository.getFileByPathAndSession(
                group.files.first().path, sessionId
            ) ?: return@mapNotNull null
            DuplicateGroup(
                hashFull = group.hashFull,
                fileCount = group.files.size,
                totalSizeBytes = group.totalSizeBytes,
                representativeFileId = representative.id,
                scanSessionId = sessionId
            )
        }
        if (groups.isNotEmpty()) scanRepository.insertDuplicateGroups(groups)

        onProgress(ScanProgress(filesSeen, bytesScanned, null))

        val completed = !cancelled
        scanRepository.updateSessionProgress(
            id = sessionId,
            completedAt = if (completed) clock() else null,
            filesSeen = filesSeen,
            bytesScanned = bytesScanned,
            completed = completed,
            cancelled = cancelled,
            error = null
        )

        return ScanResult(
            completed = completed,
            cancelled = cancelled,
            filesSeen = filesSeen,
            bytesScanned = bytesScanned,
            errors = errors
        )
    }

    private suspend fun seedCategories() {
        val tags = FileCategory.values().map { category ->
            FileTag(
                name = category.name,
                displayName = category.name,
                priority = if (category == FileCategory.DUPLICATE_EXACT) 100 else 0,
                isWarning = category == FileCategory.OTHER_APP_MEDIA
            )
        }
        fileRepository.insertTags(tags)
    }

    private suspend fun readMetadata(raw: RawFile): FileMeta? {
        val ext = raw.name.substringAfterLast('.', "").lowercase()
        if (ext !in MEDIA_EXTENSIONS) return FileMeta(mimeType = mimeFor(ext))
        return runCatching { metadataReader.read(raw.path) }.getOrNull()
            ?: FileMeta(mimeType = mimeFor(ext))
    }

    private fun mimeFor(ext: String): String? = when (ext) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "heic" -> "image/heic"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        else -> null
    }

    private fun ScannedFile.toFileMeta() = FileMeta(
        width = width,
        height = height,
        durationMs = durationMs,
        mimeType = mimeType
    )

    private data class EnrichedFile(
        val raw: RawFile,
        val meta: FileMeta?,
        val hashFull: String,
        val hashPrefix: String,
        val id: Long?
    )

    companion object {
        private val MEDIA_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "gif",
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v",
            "mp3", "m4a", "wav", "flac"
        )
    }
}