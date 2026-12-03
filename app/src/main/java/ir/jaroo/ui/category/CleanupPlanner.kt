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

    fun build(files: List<ScannedFile>, pinnedPaths: Set<String> = emptySet()): CleanupPlan {
        // Only byte-identical copies go into the automatic plan. Near-duplicate
        // clusters are advisory in the category screen and must be reviewed by
        // hand: a dHash cluster can join low-detail or similar screenshots.
        val exactGroups = DuplicateGroups.build(files, FileCategory.DUPLICATE_EXACT.name)

        fun removable(group: DuplicateGroupView): List<ScannedFile> =
            group.members.filter { it.id != group.keepId && it.path !in pinnedPaths }

        val groupsWithRemovals = exactGroups.filter { removable(it).isNotEmpty() }
        val removals = groupsWithRemovals
            .flatMap { removable(it) }
            .associateBy { it.id }

        return CleanupPlan(
            ids = removals.keys,
            groups = groupsWithRemovals.size,
            bytes = removals.values.sumOf { it.sizeBytes },
            keepPaths = groupsWithRemovals.mapNotNull { it.keep?.path }.toSet()
        )
    }
}
