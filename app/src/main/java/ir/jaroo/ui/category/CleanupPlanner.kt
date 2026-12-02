package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory

/** A concrete, confirmed-only proposal: which files to move to trash. */
data class CleanupPlan(
    val ids: Set<Long> = emptySet(),
    val groups: Int = 0,
    val bytes: Long = 0
) {
    val count: Int
        get() = ids.size

    val isEmpty: Boolean
        get() = ids.isEmpty()
}

/**
 * Builds the safe part of a cleanup: the extra copies of exact and near
 * duplicates, never the copy the advisor keeps. Nothing is deleted here; the
 * plan is only a list the user must confirm.
 */
object CleanupPlanner {

    fun build(files: List<ScannedFile>): CleanupPlan {
        val exactGroups = DuplicateGroups.build(files, FileCategory.DUPLICATE_EXACT.name)
        val exactIds = exactGroups
            .flatMap { group -> group.members }
            .mapTo(mutableSetOf()) { it.id }

        // A file can be both an exact and a near duplicate, and the two rules can
        // disagree about which copy to keep. Taking both would delete every copy
        // of the cluster, so near groups that touch an exact group are left to
        // the exact rule (under-delete is safe; over-delete is not).
        val nearGroups = DuplicateGroups.build(files, FileCategory.DUPLICATE_NEAR.name)
            .filter { group -> group.members.none { it.id in exactIds } }

        val groups = exactGroups + nearGroups

        val removals = groups
            .flatMap { group -> group.members.filter { it.id != group.keepId } }
            .associateBy { it.id }

        return CleanupPlan(
            ids = removals.keys,
            groups = groups.size,
            bytes = removals.values.sumOf { it.sizeBytes }
        )
    }
}
