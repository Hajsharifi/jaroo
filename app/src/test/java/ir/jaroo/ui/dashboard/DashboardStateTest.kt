package ir.jaroo.ui.dashboard

import ir.jaroo.scan.metadata.StorageSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DashboardStateTest {

    @Test
    fun freedAndPendingAreSeparate() {
        val state = DashboardStateBuilder.build(
            storage = StorageSummary(totalBytes = 1000, freeBytes = 400),
            freedBytes = 0,
            trashBytes = 250,
            categories = emptyList(),
            hasCompletedScan = false,
            scanning = false
        )

        assertEquals(0L, state.freedBytes)
        assertEquals(250L, state.trashBytes)
        assertEquals(600L, state.usedBytes)
    }

    @Test
    fun emptyingTrashMovesBytesFromPendingToFreed() {
        val before = DashboardStateBuilder.build(
            StorageSummary(1000, 400), freedBytes = 100, trashBytes = 300,
            emptyList(), true, false
        )
        val after = DashboardStateBuilder.build(
            StorageSummary(1000, 700), freedBytes = 400, trashBytes = 0,
            emptyList(), true, false
        )

        assertEquals(100L, before.freedBytes)
        assertEquals(300L, before.trashBytes)
        assertEquals(400L, after.freedBytes)
        assertEquals(0L, after.trashBytes)
    }

    @Test
    fun scanningFlagPassesThrough() {
        val state = DashboardStateBuilder.build(
            StorageSummary(1, 0), 0, 0, emptyList(), false, scanning = true
        )
        assertFalse(state.hasCompletedScan)
        assertEquals(true, state.scanning)
    }
}