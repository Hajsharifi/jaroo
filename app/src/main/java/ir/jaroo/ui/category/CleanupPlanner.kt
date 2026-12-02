package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory

/** A concrete, confirmed-only proposal: which files to move to trash. */
data class CleanupPlan(
    val ids: Set<Long> = emptySet(),
    val groups: Int = 0,
    val bytes: Long = 0,
    /** Copies that must still exist on disk before the plan may run. */
    val keepPaths: Set<String> = emptySet()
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
        // Only byte-identical copies go into the automatic plan. Near-duplicate
        // clusters are advisory in the category screen and must be reviewed by
        // hand: a dHash cluster can join low-detail or similar screenshots.
        val exactGroups = DuplicateGroups.build(files, FileCategory.DUPLICATE_EXACT.name)

        val removals = exactGroups
            .flatMap { group -> group.members.filter { it.id != group.keepId } }
            .associateBy { it.id }

        return CleanupPlan(
            ids = removals.keys,
            groups = exactGroups.size,
            bytes = removals.values.sumOf { it.sizeBytes },
            keepPaths = exactGroups.mapNotNull { it.keep?.path }.toSet()
        )
    }
}
