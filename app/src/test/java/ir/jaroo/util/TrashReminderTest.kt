package ir.jaroo.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashReminderTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L
    private val halfGig = 500L * 1024 * 1024

    @Test
    fun aSmallTrashIsNotWorthAReminder() {
        assertFalse(TrashReminder.shouldNotify(halfGig - 1, 0L, now))
    }

    @Test
    fun aBigTrashNeverRemindedBeforeIsWorthOne() {
        assertTrue(TrashReminder.shouldNotify(halfGig, 0L, now))
    }

    @Test
    fun aRecentReminderIsNotRepeated() {
        assertFalse(TrashReminder.shouldNotify(halfGig, now - 2 * day, now))
    }

    @Test
    fun anOldReminderIsRepeated() {
        assertTrue(TrashReminder.shouldNotify(halfGig, now - 8 * day, now))
    }

    @Test
    fun theIntervalIsConfigurable() {
        assertTrue(TrashReminder.shouldNotify(halfGig, now - 2 * day, now, minIntervalDays = 1))
    }
}
