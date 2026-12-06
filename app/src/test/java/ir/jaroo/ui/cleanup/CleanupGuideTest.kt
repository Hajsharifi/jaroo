package ir.jaroo.ui.cleanup

import ir.jaroo.ui.dashboard.CategorySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupGuideTest {

    private fun summary(
        tag: String,
        count: Int = 1,
        bytes: Long = 100,
        warning: Boolean = false
    ) = CategorySummary(
        tag = tag,
        title = tag,
        count = count,
        totalBytes = bytes,
        isWarning = warning
    )

    @Test
    fun emptyCategoriesAreNotSteps() {
        val steps = CleanupGuide.steps(
            listOf(summary("DUPLICATE_EXACT", count = 0), summary("LARGE_FILE", count = 3))
        )

        assertEquals(listOf("LARGE_FILE"), steps.map { it.tag })
    }

    @Test
    fun theSafestHighestYieldStepComesFirst() {
        val steps = CleanupGuide.steps(
            listOf(
                summary("EMPTY_FOLDER", bytes = 0),
                summary("OLD_DOWNLOAD"),
                summary("DUPLICATE_EXACT")
            )
        )

        assertEquals("DUPLICATE_EXACT", steps.first().tag)
        assertEquals("EMPTY_FOLDER", steps.last().tag)
    }

    @Test
    fun theTotalAddsUpTheSteps() {
        val steps = CleanupGuide.steps(
            listOf(summary("DUPLICATE_EXACT", bytes = 500), summary("LARGE_FILE", bytes = 250))
        )

        assertEquals(750L, CleanupGuide.totalBytes(steps))
    }

    @Test
    fun aWarningCategoryKeepsItsWarning() {
        val steps = CleanupGuide.steps(listOf(summary("OTHER_APP_MEDIA")))

        assertTrue(steps.first().isWarning)
    }

    @Test
    fun everyStepCarriesAHint() {
        val steps = CleanupGuide.steps(listOf(summary("DUPLICATE_EXACT")))

        assertTrue(steps.first().hint.isNotBlank())
    }

    @Test
    fun nothingToCleanMeansNoFirstStep() {
        assertNull(CleanupGuide.first(CleanupGuide.steps(emptyList())))
    }

    @Test
    fun theFirstStepIsTheHighestPriorityOne() {
        val steps = CleanupGuide.steps(
            listOf(summary("OLD_ARCHIVE"), summary("LARGE_VIDEO"))
        )

        assertEquals("LARGE_VIDEO", CleanupGuide.first(steps)?.tag)
    }
}
