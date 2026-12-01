package ir.jaroo.scan

import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.ExactDuplicateDetector
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.scan.detect.HeuristicTaggers
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.FileMeta

/**
 * Recomputes categories for an existing scan from cached metadata and hashes.
 * Used when the user changes thresholds: no file is re-read and no new scan runs.
 */
class TagRefilter(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun refilter(sessionId: Long, tagConfig: TagConfig) {
        seedCategories()

        val files = fileRepository.getAllFilesBySession(sessionId)
        if (files.isEmpty()) return

        val duplicates = ExactDuplicateDetector().findWithHashes(
            files = files.map { raw ->
                RawFile(
                    path = raw.path,
                    name = raw.name,
                    sizeBytes = raw.sizeBytes,
                    lastModifiedEpochMs = raw.lastModifiedEpochMs
                )
            },
            fullHashes = files.mapNotNull { it.hashFull?.let { h -> it.path to h } }.toMap(),
            minSizeBytes = 0
        )
        val duplicatePaths = duplicates.flatMap { it.files }.map { it.path }.toSet()

        val nearDuplicatePaths = runCatching {
            val hashes = files
                .filter { it.mimeType?.startsWith("image/") == true }
                .mapNotNull { file -> file.perceptualHash?.let { file.path to it } }
                .toMap()
            ir.jaroo.scan.detect.NearDuplicateDetector.group(hashes).flatMap { it }.toSet()
        }.getOrDefault(emptySet())

        for (file in files) {
            val tags = HeuristicTaggers.tagsFor(
                file = RawFile(file.path, file.name, file.sizeBytes, file.lastModifiedEpochMs),
                meta = FileMeta(file.width, file.height, file.durationMs, file.mimeType),
                nowMs = clock(),
                config = tagConfig,
                installedPackages = emptySet()
            ).toMutableSet()

            if (file.path in duplicatePaths) tags += FileCategory.DUPLICATE_EXACT
            if (file.path in nearDuplicatePaths) tags += FileCategory.DUPLICATE_NEAR

            fileRepository.setTagRefs(file.id, tags.map { it.name }.toSet())
        }

        scanRepository.deleteDuplicateGroupsBySession(sessionId)
        val groups = duplicates.mapNotNull { group ->
            val rep = fileRepository.getFileByPathAndSession(group.files.first().path, sessionId)
                ?: return@mapNotNull null
            DuplicateGroup(
                hashFull = group.hashFull,
                fileCount = group.files.size,
                totalSizeBytes = group.totalSizeBytes,
                representativeFileId = rep.id,
                scanSessionId = sessionId
            )
        }
        if (groups.isNotEmpty()) scanRepository.insertDuplicateGroups(groups)
    }

    private suspend fun seedCategories() {
        fileRepository.insertTags(
            FileCategory.values().map { category ->
                FileTag(
                    name = category.name,
                    displayName = category.name,
                    priority = if (category == FileCategory.DUPLICATE_EXACT) 100 else 0,
                    isWarning = category == FileCategory.OTHER_APP_MEDIA
                )
            }
        )
    }
}