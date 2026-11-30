package ir.jaroo.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryGuardTest {

    @Test
    fun pausesBelowFifteenPercentWhenNotCharging() {
        assertTrue(BatteryGuard.shouldPause(levelPercent = 10, charging = false))
        assertTrue(BatteryGuard.shouldPause(levelPercent = 14, charging = false))
    }

    @Test
    fun doesNotPauseAtFifteenOrAbove() {
        assertFalse(BatteryGuard.shouldPause(levelPercent = 15, charging = false))
        assertFalse(BatteryGuard.shouldPause(levelPercent = 80, charging = false))
    }

    @Test
    fun neverPausesWhileCharging() {
        assertFalse(BatteryGuard.shouldPause(levelPercent = 1, charging = true))
    }
}