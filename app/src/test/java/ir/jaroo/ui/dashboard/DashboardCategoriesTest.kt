package ir.jaroo.ui.dashboard

import ir.jaroo.data.db.dao.TagDao
import ir.jaroo.scan.detect.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardCategoriesTest {

    @Test
    fun emptyFolderCategoryAppearsOnlyWhenCountIsPositive() {
        val stats = mapOf(
            FileCategory.LARGE_FILE.name to TagDao.TagStats(
                tagName = FileCategory.LARGE_FILE.name,
                count = 2,
                totalSize = 100
            )
        )

        assertTrue(
            DashboardCategories.build(stats, 0)
                .none { it.tag == FileCategory.EMPTY_FOLDER.name }
        )

        val withFolders = DashboardCategories.build(stats, 3)
        val folder = withFolders.single { it.tag == FileCategory.EMPTY_FOLDER.name }
        assertEquals(3, folder.count)
        assertEquals(0L, folder.totalBytes)
    }
}
