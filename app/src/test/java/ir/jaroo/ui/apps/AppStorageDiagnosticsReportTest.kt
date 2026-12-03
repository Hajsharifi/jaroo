package ir.jaroo.ui.apps

import ir.jaroo.scan.metadata.AppStorageDiagnostics
import ir.jaroo.scan.metadata.AppStorageVolume
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStorageDiagnosticsReportTest {

    @Test
    fun reportContainsTheFieldsNeededToDiagnose() {
        val diagnostics = AppStorageDiagnostics(
            permissionGranted = true,
            appOpMode = 0,
            appOpLabel = "allowed",
            volumes = listOf(
                AppStorageVolume("Internal storage", "uuid-1", isPrimary = true, state = "mounted")
            ),
            packageCount = 10,
            successCount = 8,
            failureCount = 2,
            lastError = "SecurityException: nope",
            usedUuid = "uuid-1",
            usedMethod = "queryStatsForPackage"
        )

        val text = AppStorageDiagnosticsReport.format(diagnostics)

        assertTrue(text.contains("permissionGranted=true"))
        assertTrue(text.contains("appOp=allowed"))
        assertTrue(text.contains("success=8"))
        assertTrue(text.contains("failures=2"))
        assertTrue(text.contains("SecurityException"))
        assertTrue(text.contains("Internal storage"))
        assertTrue(text.contains("queryStatsForPackage"))
    }
}
