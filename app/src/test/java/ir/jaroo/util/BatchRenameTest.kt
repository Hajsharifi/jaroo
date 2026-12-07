package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchRenameTest {

    private fun files(vararg names: String): List<Pair<String, String>> =
        names.mapIndexed { i, n -> "/sdcard/DCIM/$n" to n }

    @Test
    fun aBlankPrefixProducesNoPlan() {
        assertEquals(emptyList<RenameStep>(), BatchRename.plan(files("a.jpg"), "  "))
    }

    @Test
    fun filesAreRenamedInOrderWithANumber() {
        val plan = BatchRename.plan(files("a.jpg", "b.jpg"), "Trip")

        assertEquals(listOf("Trip-001.jpg", "Trip-002.jpg"), plan.map { it.newName })
    }

    @Test
    fun theExtensionIsPreserved() {
        val plan = BatchRename.plan(files("photo.PNG"), "x")

        assertEquals("x-001.png", plan.first().newName)
    }

    @Test
    fun filesWithoutExtensionAreFine() {
        val plan = BatchRename.plan(files("LICENSE"), "x")

        assertEquals("x-001", plan.first().newName)
    }

    @Test
    fun anExistingNameIsNotOverwritten() {
        val plan = BatchRename.plan(
            files("a.jpg", "b.jpg"),
            "x",
            existingNames = setOf("x-001.jpg")
        )

        assertEquals("x-002.jpg", plan[0].newName)
        assertEquals("x-003.jpg", plan[1].newName)
    }

    @Test
    fun theBatchIsCapped() {
        val many = (1..600).map { "f$it.jpg" }
        val plan = BatchRename.plan(many.map { "/sdcard/$it" to it }, "x")

        assertEquals(BatchRename.MAX_FILES, plan.size)
    }

    @Test
    fun anUnchangedNameIsSkipped() {
        val plan = BatchRename.plan(files("x-001.jpg"), "x")

        assertTrue(plan.isEmpty())
    }
}
