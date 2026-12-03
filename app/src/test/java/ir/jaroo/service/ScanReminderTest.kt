package ir.jaroo.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanReminderTest {

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun noPreviousScanIsDue() {
        assertTrue(ScanReminder.isDue(null, nowEpochMs = 1000, intervalDays = 7))
    }

    @Test
    fun recentScanIsNotDue() {
        val now = 10 * day
        assertFalse(ScanReminder.isDue(now - day, now, intervalDays = 7))
    }

    @Test
    fun oldScanIsDue() {
        val now = 10 * day
        assertTrue(ScanReminder.isDue(now - 8 * day, now, intervalDays = 7))
    }

    @Test
    fun zeroIntervalIsTreatedAsOneDay() {
        val now = 10 * day
        assertTrue(ScanReminder.isDue(now - day, now, intervalDays = 0))
    }
}
