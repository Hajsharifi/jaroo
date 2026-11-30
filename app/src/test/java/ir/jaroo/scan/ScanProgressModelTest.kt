package ir.jaroo.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanProgressModelTest {

    @Test
    fun phaseWeightsSumToOne() {
        val total = ScanPhase.entries.sumOf { it.weight.toDouble() }
        assertEquals(1.0, total, 1e-6)
    }

    @Test
    fun phaseBoundariesAreCumulative() {
        assertEquals(5f, percentAtEndOf(ScanPhase.COUNTING), 0.01f)
        assertEquals(45f, percentAtEndOf(ScanPhase.METADATA), 0.01f)
        assertEquals(70f, percentAtEndOf(ScanPhase.HASHING), 0.01f)
        assertEquals(80f, percentAtEndOf(ScanPhase.DUPLICATES), 0.01f)
        assertEquals(98f, percentAtEndOf(ScanPhase.TAGGING), 0.01f)
        assertEquals(100f, percentAtEndOf(ScanPhase.FINISHING), 0.01f)
    }

    @Test
    fun halfOfCountingIsTwoAndAHalfPercent() {
        assertEquals(2.5f, ScanProgressCalculator.overall(ScanPhase.COUNTING, 0.5f), 0.01f)
    }

    @Test
    fun fractionIsClampedToUnitRange() {
        assertEquals(
            ScanProgressCalculator.overall(ScanPhase.HASHING, 1f),
            ScanProgressCalculator.overall(ScanPhase.HASHING, 4f),
            0.001f
        )
        assertEquals(
            ScanProgressCalculator.overall(ScanPhase.HASHING, 0f),
            ScanProgressCalculator.overall(ScanPhase.HASHING, -3f),
            0.001f
        )
    }

    @Test
    fun overallPercentNeverExceedsHundred() {
        ScanPhase.entries.forEach { phase ->
            val p = ScanProgressCalculator.overall(phase, 1f)
            assertEquals(true, p in 0f..100f)
        }
    }

    @Test
    fun etaIsNullWithoutRate() {
        assertNull(ScanProgressCalculator.etaSeconds(remainingFiles = 10, filesPerSecond = 0.0))
        assertNull(ScanProgressCalculator.etaSeconds(remainingFiles = 10, filesPerSecond = -1.0))
    }

    @Test
    fun etaRoundsUpToWholeSeconds() {
        assertEquals(20L, ScanProgressCalculator.etaSeconds(remainingFiles = 10, filesPerSecond = 0.5))
        assertEquals(4L, ScanProgressCalculator.etaSeconds(remainingFiles = 10, filesPerSecond = 3.0))
        assertEquals(0L, ScanProgressCalculator.etaSeconds(remainingFiles = 0, filesPerSecond = 3.0))
    }

    @Test
    fun progressSnapshotCarriesPhaseAndTotals() {
        val snapshot = ScanProgressCalculator.at(
            phase = ScanPhase.METADATA,
            fraction = 0.5f,
            filesSeen = 120,
            totalFiles = 500,
            bytesScanned = 1_000L,
            currentPath = "/storage/emulated/0/DCIM/a.jpg"
        )

        assertEquals(ScanPhase.METADATA, snapshot.phase)
        assertEquals(120, snapshot.filesSeen)
        assertEquals(500, snapshot.totalFiles)
        assertEquals(1_000L, snapshot.bytesScanned)
        assertEquals("/storage/emulated/0/DCIM/a.jpg", snapshot.currentPath)
        assertEquals(25f, snapshot.overallPercent, 0.01f)
    }

    @Test
    fun pausedSnapshotKeepsPercent() {
        val snapshot = ScanProgressCalculator.at(
            phase = ScanPhase.TAGGING,
            fraction = 0.25f,
            filesSeen = 10,
            totalFiles = 40,
            bytesScanned = 0L,
            currentPath = null,
            paused = true
        )
        assertEquals(84.5f, snapshot.overallPercent, 0.01f)
        assertEquals(true, snapshot.paused)
    }

    private fun percentAtEndOf(phase: ScanPhase): Float =
        ScanProgressCalculator.overall(phase, 1f)
}
