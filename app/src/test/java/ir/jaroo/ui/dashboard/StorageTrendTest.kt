package ir.jaroo.ui.dashboard

import ir.jaroo.data.db.entity.ScanSession
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageTrendTest {

    private fun session(id: Long, startedAt: Long, bytes: Long, completed: Boolean = true) =
        ScanSession(
            id = id,
            startedAt = startedAt,
            bytesScanned = bytes,
            isCompleted = completed
        )

    @Test
    fun keepsOnlyCompletedSessionsOldestFirst() {
        val trend = StorageTrend.build(
            listOf(
                session(1, 30, 300),
                session(2, 10, 100),
                session(3, 20, 200, completed = false)
            )
        )

        assertEquals(listOf(100L, 300L), trend.map { it.bytes })
    }

    @Test
    fun keepsTheLastTenSessions() {
        val sessions = (1..12).map { session(it.toLong(), it.toLong(), it * 100L) }

        val trend = StorageTrend.build(sessions)

        assertEquals(10, trend.size)
        assertEquals(300L, trend.first().bytes)
        assertEquals(1200L, trend.last().bytes)
    }
}
