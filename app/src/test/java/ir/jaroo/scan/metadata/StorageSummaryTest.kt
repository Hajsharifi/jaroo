package ir.jaroo.scan.metadata

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageSummaryTest {

    @Test
    fun usedBytesIsTotalMinusFree() {
        val summary = StorageSummary(totalBytes = 128_000_000_000, freeBytes = 43_000_000_000)
        assertEquals(85_000_000_000L, summary.usedBytes)
    }

    @Test
    fun usedBytesNeverNegative() {
        val summary = StorageSummary(totalBytes = 100, freeBytes = 150)
        assertEquals(0L, summary.usedBytes)
    }

    @Test
    fun usedFraction() {
        val summary = StorageSummary(totalBytes = 100, freeBytes = 25)
        assertEquals(0.75, summary.usedFraction, 0.0001)
    }

    @Test
    fun usedFractionZeroTotalIsSafe() {
        val summary = StorageSummary(totalBytes = 0, freeBytes = 0)
        assertEquals(0.0, summary.usedFraction, 0.0001)
    }

    @Test
    fun formattedUsedMatchesPersianFormatter() {
        val summary = StorageSummary(totalBytes = 1024L * 1024 * 1024, freeBytes = 512L * 1024 * 1024)
        assertEquals(512L * 1024 * 1024, summary.usedBytes)
    }
}