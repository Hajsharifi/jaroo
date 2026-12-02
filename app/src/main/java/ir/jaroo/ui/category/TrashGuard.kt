package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile

/**
 * Refuses a trash action that would remove every copy of a duplicate group, or
 * whose "keep" copy has disappeared since the scan.
 *
 * The check is advisory-safe: when in doubt it returns false and the UI reloads
 * instead of moving files.
 */
object TrashGuard {

    fun canTrash(
        filesToTrash: List<ScannedFile>,
        groups: List<DuplicateGroupView>,
        exists: (String) -> Boolean
    ): Boolean {
        val ids = filesToTrash.mapTo(mutableSetOf()) { it.id }

        for (group in groups) {
            val groupIds = group.members.mapTo(mutableSetOf()) { it.id }
            val trashing = groupIds.intersect(ids)
            if (trashing.isEmpty()) continue

            // Never delete the whole group.
            if (trashing.size == groupIds.size) return false
            // Never delete the copy the advisor keeps.
            if (group.keepId in trashing) return false
            // The kept copy must still be on disk.
            val keep = group.keep ?: return false
            if (!exists(keep.path)) return false
        }
        return true
    }
}
