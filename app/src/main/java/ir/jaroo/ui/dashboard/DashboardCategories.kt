package ir.jaroo.ui.dashboard

import ir.jaroo.data.db.dao.TagDao
import ir.jaroo.scan.CategoryCatalog
import ir.jaroo.scan.detect.FileCategory

/**
 * Turns tag statistics plus the empty-folder count into the dashboard cards.
 *
 * Empty folders are not files, so they never appear in the tag cross-reference
 * table; the count comes from `empty_folders` instead. Keeping the mapping pure
 * lets the “only when positive” rule be tested without Android.
 */
object DashboardCategories {

    fun build(
        stats: Map<String, TagDao.TagStats>,
        emptyFolderCount: Int
    ): List<CategorySummary> = CategoryCatalog.orderedNames.mapNotNull { name ->
        val info = CategoryCatalog.info(name)
        if (name == FileCategory.EMPTY_FOLDER.name) {
            if (emptyFolderCount <= 0) return@mapNotNull null
            CategorySummary(
                tag = name,
                title = info.title,
                count = emptyFolderCount,
                totalBytes = 0,
                isWarning = info.warning,
                aiHint = info.fallbackHint
            )
        } else {
            val s = stats[name] ?: return@mapNotNull null
            CategorySummary(
                tag = name,
                title = info.title,
                count = s.count,
                totalBytes = s.totalSize,
                isWarning = info.warning,
                aiHint = info.fallbackHint
            )
        }
    }
}
