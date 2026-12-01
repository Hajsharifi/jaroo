package ir.jaroo.ai.tools

import ir.jaroo.ai.FileFact
import ir.jaroo.ai.ScanSummary
import ir.jaroo.ai.StorageFact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageToolsTest {

    private val summary = ScanSummary(
        sessionId = 1,
        totalFiles = 120,
        totalBytes = 5L * 1024 * 1024 * 1024,
        freedBytes = 100L * 1024 * 1024,
        trashBytes = 50L * 1024 * 1024,
        facts = listOf(
            StorageFact("DUPLICATE_EXACT", "تکراری", 10, 900L * 1024 * 1024, warning = false),
            StorageFact("BLURRY", "تار", 3, 30L * 1024 * 1024, warning = false),
            StorageFact("OTHER_APP_MEDIA", "واتساپ", 5, 200L * 1024 * 1024, warning = true)
        ),
        topFiles = listOf(
            FileFact(1, "a.mp4", "/a.mp4", 2L * 1024 * 1024 * 1024),
            FileFact(2, "b.zip", "/b.zip", 1L * 1024 * 1024 * 1024)
        )
    )

    @Test
    fun summaryReportsFilesAndCategories() {
        val result = StorageTools(summary).storageSummary()

        assertEquals("ok", result["status"])
        assertEquals(120, result["files"])
        @Suppress("UNCHECKED_CAST")
        val categories = result["categories"] as List<Map<String, Any>>
        assertEquals(3, categories.size)
        assertTrue(categories.any { it["tag"] == "DUPLICATE_EXACT" })
    }

    @Test
    fun withoutAScanTheToolsSaySo() {
        assertEquals("no_scan", StorageTools(null).storageSummary()["status"])
        assertTrue(StorageTools(null).largestFiles().isEmpty())
        assertEquals("no_scan", StorageTools(null).cleanupPlan()["status"])
    }

    @Test
    fun largestFilesAreSortedAndCapped() {
        val tools = StorageTools(summary)

        val all = tools.largestFiles(10)
        assertEquals(listOf("a.mp4", "b.zip"), all.map { it["name"] })

        assertEquals(1, tools.largestFiles(1).size)
        assertEquals(2, tools.largestFiles(999).size)
    }

    @Test
    fun unknownCategoryListsWhatExists() {
        val result = StorageTools(summary).category("NOPE")
        assertEquals("not_found", result["status"])
    }

    @Test
    fun cleanupPlanSkipsWarningCategoriesAndNeverDeletes() {
        val result = StorageTools(summary).cleanupPlan()

        val note = result["note"] as String
        assertTrue(note.contains("حذف"))

        @Suppress("UNCHECKED_CAST")
        val steps = result["steps"] as List<Map<String, Any>>
        assertEquals(2, steps.size)
        assertTrue(steps.none { it["category"] == "واتساپ" })
    }
}
