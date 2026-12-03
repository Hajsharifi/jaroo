package ir.jaroo.ui.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideContentTest {

    @Test
    fun everySectionHasTitleAndBody() {
        assertTrue(GuideContent.sections.size >= 8)
        GuideContent.sections.forEach { section ->
            assertTrue(section.title.isNotBlank())
            assertTrue(section.body.isNotBlank())
        }
    }

    @Test
    fun titlesAreUnique() {
        val titles = GuideContent.sections.map { it.title }
        assertEquals(titles.size, titles.toSet().size)
    }
}
