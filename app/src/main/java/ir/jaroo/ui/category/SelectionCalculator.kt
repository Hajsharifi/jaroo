package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile

/** Pure selection math shared by the category screen. */
object SelectionCalculator {

    /** Total bytes of the selected files. Selection is a set of ids, so no double counting. */
    fun selectedBytes(selectedIds: Set<Long>, files: List<ScannedFile>): Long =
        files.filter { it.id in selectedIds }.sumOf { it.sizeBytes }

    /** Drops duplicate paths (a file can appear under several tags). */
    fun dedupeByPath(files: List<ScannedFile>): List<ScannedFile> =
        files.distinctBy { it.path }

    /** True when every selectable file is selected. */
    fun allSelected(selectedIds: Set<Long>, files: List<ScannedFile>): Boolean =
        files.isNotEmpty() && files.all { it.id in selectedIds }

    /** Toggles one id and returns the new selection. */
    fun toggle(selectedIds: Set<Long>, id: Long): Set<Long> =
        if (id in selectedIds) selectedIds - id else selectedIds + id
}