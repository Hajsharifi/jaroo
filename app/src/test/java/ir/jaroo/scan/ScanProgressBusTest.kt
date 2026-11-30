package ir.jaroo.scan

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ScanProgressBusTest {

    @Before
    fun setUp() = ScanProgressBus.reset()

    @After
    fun tearDown() = ScanProgressBus.reset()

    @Test
    fun startsEmpty() {
        assertNull(ScanProgressBus.progress.value)
    }

    @Test
    fun keepsOnlyTheLatestSnapshot() {
        val first = snapshot(0.1f)
        val second = snapshot(0.7f)

        ScanProgressBus.publish(first)
        assertEquals(first, ScanProgressBus.progress.value)

        ScanProgressBus.publish(second)
        assertEquals(second, ScanProgressBus.progress.value)
    }

    @Test
    fun resetClearsTheSnapshot() {
        ScanProgressBus.publish(snapshot(0.3f))
        ScanProgressBus.reset()
        assertNull(ScanProgressBus.progress.value)
    }

    private fun snapshot(fraction: Float) = ScanProgressCalculator.at(
        phase = ScanPhase.METADATA,
        fraction = fraction,
        filesSeen = 10,
        totalFiles = 100,
        bytesScanned = 0L,
        currentPath = null
    )
}
