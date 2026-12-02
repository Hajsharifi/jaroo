package ir.jaroo.scan

import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.scan.detect.NearDuplicateDetector

/**
 * Rebuilds the duplicate tags and groups from stored hashes.
 *
 * Deleting one copy used to leave its partner tagged as a duplicate and shown
 * in the category with no group to belong to. This runs after trash and restore
 * and only looks at rows already in the database; no file is read.
 */
class DuplicateReconciler(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository
) {

    suspend fun reconcile(sessionId: Long) {
        val files = fileRepository.getAllFilesBySession(sessionId)

        val exactGroups = files
            .filter { !it.hashFull.isNullOrBlank() }
            .groupBy { it.hashFull!! }
            .values
            .filter { it.size >= 2 }
        val exactIds = exactGroups.flatten().mapTo(mutableSetOf()) { it.id }

        val nearHashes = files
            .filter { it.mimeType?.startsWith("image/") == true && it.perceptualHash != null }
            .associate { it.path to it.perceptualHash!! }
        val nearPaths = runCatching {
            NearDuplicateDetector.group(nearHashes).flatten().toSet()
        }.getOrDefault(emptySet())
        val nearIds = files
            .filter { it.path in nearPaths }
            .mapTo(mutableSetOf()) { it.id }

        fileRepository.replaceTagMembers(FileCategory.DUPLICATE_EXACT.name, exactIds)
        fileRepository.replaceTagMembers(FileCategory.DUPLICATE_NEAR.name, nearIds)

        scanRepository.deleteDuplicateGroupsBySession(sessionId)
        val groups = exactGroups.mapNotNull { group ->
            val representative = group.firstOrNull() ?: return@mapNotNull null
            DuplicateGroup(
                hashFull = representative.hashFull!!,
                fileCount = group.size,
                totalSizeBytes = group.sumOf { it.sizeBytes },
                representativeFileId = representative.id,
                scanSessionId = sessionId
            )
        }
        if (groups.isNotEmpty()) scanRepository.insertDuplicateGroups(groups)
    }
}
