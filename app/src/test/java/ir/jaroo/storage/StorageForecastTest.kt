package ir.jaroo.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StorageForecastTest {

    private val day = 24L * 60 * 60 * 1000
    private val gb = 1024L * 1024 * 1024

    @Test
    fun projectsDaysUntilFullFromLinearGrowth() {
        val points = listOf(
            0L to 1 * gb,
            day to 2 * gb,
            2 * day to 3 * gb
        )

        val forecast = StorageForecastCalculator.forecast(points, totalBytes = 10 * gb, nowMs = 5 * day)

        assertEquals(gb, forecast.dailyGrowthBytes)
        assertEquals(4, forecast.daysUntilFull)
    }

    @Test
    fun flatUsageHasNoFullDate() {
        val points = listOf(0L to 5 * gb, day to 5 * gb)
        val forecast = StorageForecastCalculator.forecast(points, totalBytes = 10 * gb, nowMs = 2 * day)
        assertEquals(0L, forecast.dailyGrowthBytes)
        assertNull(forecast.daysUntilFull)
    }

    @Test
    fun onePointIsNotEnough() {
        val forecast = StorageForecastCalculator.forecast(
            listOf(0L to gb),
            totalBytes = 10 * gb,
            nowMs = day
        )
        assertNull(forecast.daysUntilFull)
    }

    @Test
    fun alreadyFullReportsZeroDays() {
        val points = listOf(0L to 9 * gb, day to 10 * gb)
        val forecast = StorageForecastCalculator.forecast(points, totalBytes = 10 * gb, nowMs = day)
        assertNotNull(forecast.daysUntilFull)
        assertEquals(0, forecast.daysUntilFull)
    }
}
