package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile

/**
 * Turns a duplicate category into a decision: which copy to keep, and which
 * copies are safe to suggest. It is advisory only; nothing is ever selected
 * without the user.
 */
object DuplicateAdvisor {

    data class Advice(
        val keepIds: Set<Long> = emptySet(),
        val suggestedDeleteIds: Set<Long> = emptySet()
    )

    fun advise(files: List<ScannedFile>, tag: String): Advice {
        val groups = DuplicateGroups.build(files, tag)
        if (groups.isEmpty()) return Advice()

        val keep = groups.mapTo(mutableSetOf()) { it.keepId }
        val remove = groups.flatMap { group ->
            group.members.filter { it.id != group.keepId }
        }.mapTo(mutableSetOf()) { it.id }
        return Advice(keep, remove)
    }
}
