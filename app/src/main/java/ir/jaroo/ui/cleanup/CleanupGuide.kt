package ir.jaroo.ui.cleanup

import ir.jaroo.scan.CategoryCatalog
import ir.jaroo.ui.dashboard.CategorySummary

/** One stop on the guided cleanup. */
data class CleanupStep(
    val tag: String,
    val title: String,
    val count: Int,
    val bytes: Long,
    val isWarning: Boolean,
    val hint: String
)

/**
 * Turns the dashboard categories into an ordered cleanup path.
 *
 * The order comes from [CategoryCatalog]'s priority: the safest, highest-yield
 * categories first, the ones that need care last. Nothing is deleted here; a
 * step only opens the category the user already knows.
 */
object CleanupGuide {

    fun steps(categories: List<CategorySummary>): List<CleanupStep> =
        categories
            .filter { it.count > 0 }
            .sortedByDescending { CategoryCatalog.info(it.tag).priority }
            .map { summary ->
                val info = CategoryCatalog.info(summary.tag)
                CleanupStep(
                    tag = summary.tag,
                    title = summary.title,
                    count = summary.count,
                    bytes = summary.totalBytes,
                    isWarning = summary.isWarning || info.warning,
                    hint = summary.aiHint ?: info.fallbackHint
                )
            }

    /** Space the steps can free; empty folders contribute nothing. */
    fun totalBytes(steps: List<CleanupStep>): Long = steps.sumOf { it.bytes }

    /** The step to start with, or null when there is nothing to clean. */
    fun first(steps: List<CleanupStep>): CleanupStep? = steps.firstOrNull()
}
