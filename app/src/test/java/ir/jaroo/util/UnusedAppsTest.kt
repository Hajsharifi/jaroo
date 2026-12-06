package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnusedAppsTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun app(pkg: String, bytes: Long = 100) =
        AppStorageEntry(pkg, pkg, dataBytes = bytes)

    @Test
    fun anAppUsedYesterdayIsNotUnused() {
        val selected = UnusedApps.select(
            listOf(app("com.a")),
            mapOf("com.a" to now - day),
            now
        )

        assertTrue(selected.isEmpty())
    }

    @Test
    fun anAppUsedTwoHundredDaysAgoIsUnused() {
        val selected = UnusedApps.select(
            listOf(app("com.a")),
            mapOf("com.a" to now - 200 * day),
            now
        )

        assertEquals(listOf("com.a"), selected.map { it.packageName })
    }

    @Test
    fun anAppWithNoUsageRecordIsNotGuessedToBeUnused() {
        val selected = UnusedApps.select(listOf(app("com.a")), emptyMap(), now)

        assertTrue(selected.isEmpty())
    }

    @Test
    fun theThresholdIsConfigurable() {
        val selected = UnusedApps.select(
            listOf(app("com.a")),
            mapOf("com.a" to now - 40 * day),
            now,
            thresholdDays = 30
        )

        assertEquals(listOf("com.a"), selected.map { it.packageName })
    }

    @Test
    fun theTotalAddsUpTheSelectedApps() {
        val selected = UnusedApps.select(
            listOf(app("com.a", 100), app("com.b", 250)),
            mapOf("com.a" to now - 300 * day, "com.b" to now - 400 * day),
            now
        )

        assertEquals(350L, UnusedApps.totalBytes(selected))
    }

    @Test
    fun aZeroTimestampIsTreatedAsUnknown() {
        val selected = UnusedApps.select(listOf(app("com.a")), mapOf("com.a" to 0L), now)

        assertTrue(selected.isEmpty())
    }
}
