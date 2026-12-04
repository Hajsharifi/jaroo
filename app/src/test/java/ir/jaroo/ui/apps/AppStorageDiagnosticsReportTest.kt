package ir.jaroo.ui.apps

import ir.jaroo.scan.metadata.AppStorageDiagnostics
import ir.jaroo.scan.metadata.AppStorageVolume
import ir.jaroo.scan.metadata.AppStorageVolumeStat
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStorageDiagnosticsReportTest {

    private val diagnostics = AppStorageDiagnostics(
        permissionGranted = true,
        appOpMode = 0,
        appOpLabel = "allowed",
        volumes = listOf(
            AppStorageVolume("Internal storage", "uuid-1", isPrimary = true, state = "mounted")
        ),
        volumeStats = listOf(
            AppStorageVolumeStat(
                uuid = "uuid-1",
                kind = "internal",
                packagesOk = 8,
                packagesFailed = 2,
                totalBytes = 1024,
                lastError = "SecurityException: nope"
            )
        ),
        packageCount = 10,
        successCount = 8,
        failureCount = 2,
        lastError = "SecurityException: nope",
        usedUuid = "uuid-1",
        usedMethod = "queryStatsForPackage",
        source = "android"
    )

    @Test
    fun reportContainsTheFieldsNeededToDiagnose() {
        val text = AppStorageDiagnosticsReport.format(diagnostics)

        assertTrue(text.contains("permissionGranted=true"))
        assertTrue(text.contains("appOp=allowed"))
        assertTrue(text.contains("success=8"))
        assertTrue(text.contains("failures=2"))
        assertTrue(text.contains("SecurityException"))
        assertTrue(text.contains("Internal storage"))
        assertTrue(text.contains("queryStatsForPackage"))
    }

    @Test
    fun reportShowsWhatEachVolumeReturned() {
        val text = AppStorageDiagnosticsReport.format(diagnostics)

        assertTrue(text.contains("uuid=uuid-1"))
        assertTrue(text.contains("kind=internal"))
        assertTrue(text.contains("ok=8"))
        assertTrue(text.contains("failed=2"))
        assertTrue(text.contains("bytes=1024"))
    }

    @Test
    fun reportShowsWhereTheNumbersCameFrom() {
        val text = AppStorageDiagnosticsReport.format(diagnostics)

        assertTrue(text.contains("source=android"))
    }
}
