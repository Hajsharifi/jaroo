package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionCalculatorTest {

    private fun file(id: Long, path: String, size: Long) = ScannedFile(
        id = id,
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = "image/jpeg",
        width = 1,
        height = 1,
        durationMs = null,
        scanSessionId = 1
    )

    @Test
    fun selectedBytesCountsEachFileOnce() {
        val files = listOf(
            file(1, "/a.jpg", 100),
            file(2, "/b.jpg", 200)
        )
        assertEquals(300L, SelectionCalculator.selectedBytes(setOf(1, 2), files))
    }

    @Test
    fun emptySelectionIsZero() {
        val files = listOf(file(1, "/a.jpg", 100))
        assertEquals(0L, SelectionCalculator.selectedBytes(emptySet(), files))
    }

    @Test
    fun sameFileAcrossTwoCategoriesCountsOnce() {
        val shared = file(1, "/shared.jpg", 500)
        val categoryA = listOf(shared, file(2, "/x.jpg", 100))
        val categoryB = listOf(shared, file(3, "/y.jpg", 200))

        val union = SelectionCalculator.dedupeByPath(categoryA + categoryB)
        assertEquals(3, union.size)
        assertEquals(500L + 100L + 200L, union.sumOf { it.sizeBytes })
    }

    @Test
    fun toggleAddsAndRemoves() {
        var selection = emptySet<Long>()
        selection = SelectionCalculator.toggle(selection, 5)
        assertTrue(5L in selection)
        selection = SelectionCalculator.toggle(selection, 5)
        assertFalse(5L in selection)
    }

    @Test
    fun allSelectedSemantics() {
        val files = listOf(file(1, "/a.jpg", 1), file(2, "/b.jpg", 2))
        assertTrue(SelectionCalculator.allSelected(setOf(1, 2), files))
        assertFalse(SelectionCalculator.allSelected(setOf(1), files))
        assertFalse(SelectionCalculator.allSelected(emptySet(), emptyList()))
    }
}