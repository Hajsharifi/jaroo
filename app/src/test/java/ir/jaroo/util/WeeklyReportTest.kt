package ir.jaroo.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReportTest {

    @Test
    fun aWeekWithFreedSpaceSaysSo() {
        val text = WeeklyReport.summary(500L * 1024 * 1024, 0, 0, 1)

        assertTrue(text.contains("آزاد کردی"))
    }

    @Test
    fun aFullTrashIsMentioned() {
        val text = WeeklyReport.summary(0, 800L * 1024 * 1024, 0, 1)

        assertTrue(text.contains("سبد"))
    }

    @Test
    fun anOldScanAsksForANewOne() {
        val text = WeeklyReport.summary(0, 0, 0, 12)

        assertTrue(text.contains("اسکن"))
        assertTrue(text.contains("۱۲"))
    }

    @Test
    fun aFreshScanIsNotNagging() {
        val text = WeeklyReport.summary(0, 0, 0, 2)

        assertFalse(text.contains("یک اسکن تازه"))
    }

    @Test
    fun nothingToSayMeansNoNotification() {
        assertFalse(WeeklyReport.worthNotifying(0, 0, 0))
    }

    @Test
    fun anythingToSayMeansANotification() {
        assertTrue(WeeklyReport.worthNotifying(1, 0, 0))
        assertTrue(WeeklyReport.worthNotifying(0, 1, 0))
        assertTrue(WeeklyReport.worthNotifying(0, 0, 1))
    }
}
