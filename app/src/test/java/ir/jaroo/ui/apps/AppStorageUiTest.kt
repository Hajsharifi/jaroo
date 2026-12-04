package ir.jaroo.ui.apps

import ir.jaroo.scan.metadata.AppStorageDiagnostics
import ir.jaroo.scan.metadata.AppStorageVolumeStat
import ir.jaroo.util.AppStorageEntry
import ir.jaroo.util.AppStorageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The state and the wording of the app-storage screen. */
class AppStorageUiTest {

    private fun diagnostics(
        permissionGranted: Boolean = true,
        appOpMode: Int = 0,
        source: String = "android",
        failureCount: Int = 0
    ) = AppStorageDiagnostics(
        permissionGranted = permissionGranted,
        appOpMode = appOpMode,
        appOpLabel = "allowed",
        volumes = emptyList(),
        volumeStats = listOf(
            AppStorageVolumeStat("uuid-1", "internal", 3, 1, 100, null)
        ),
        packageCount = 4,
        successCount = 3,
        failureCount = failureCount,
        lastError = null,
        usedUuid = "uuid-1",
        usedMethod = "queryStatsForPackage",
        source = source
    )

    @Test
    fun whileLoadingThereIsAlreadyAReportToCopy() {
        val state = AppStorageUi.pending(
            access = AppStorageStatus.Access.MISSING,
            appOpMode = 3,
            permissionGranted = false
        )

        assertTrue(state.loading)
        assertNotNull("the report button must exist before the query finishes", state.diagnostics)
        assertEquals("pending", state.diagnostics!!.usedMethod)
    }

    @Test
    fun thePendingReportKeepsTheRawPermissionCheckApartFromTheAppOp() {
        val allowed = AppStorageUi.pending(
            access = AppStorageStatus.Access.GRANTED,
            appOpMode = 0,
            permissionGranted = false
        )

        assertFalse("the raw check said no, so the report must say no", allowed.diagnostics!!.permissionGranted)
        assertEquals(0, allowed.diagnostics!!.appOpMode)
    }

    @Test
    fun thePermissionCardShowsUntilTheAccessIsGranted() {
        val missing = AppStorageUi.pending(AppStorageStatus.Access.MISSING, 3, permissionGranted = false)
        val rejected = AppStorageUi.pending(AppStorageStatus.Access.REJECTED, 1, permissionGranted = false)

        assertTrue(missing.showPermissionCard)
        assertTrue(rejected.showPermissionCard)
    }

    @Test
    fun aGrantedAccessHidesThePermissionCard() {
        val state = AppStorageUi.pending(AppStorageStatus.Access.GRANTED, 0, permissionGranted = true)

        assertFalse(state.showPermissionCard)
        assertTrue(state.permissionGranted)
    }

    @Test
    fun theLoadedStateRanksTheAppsAndDropsEmptyOnes() {
        val state = AppStorageUi.loaded(
            access = AppStorageStatus.Access.GRANTED,
            appOpMode = 0,
            entries = listOf(
                AppStorageEntry("com.small", "کوچک", dataBytes = 10),
                AppStorageEntry("com.big", "بزرگ", dataBytes = 900),
                AppStorageEntry("com.empty", "خالی", dataBytes = 0)
            ),
            diagnostics = diagnostics()
        )

        assertEquals(listOf("com.big", "com.small"), state.entries.map { it.packageName })
        assertFalse(state.loading)
        assertNull(state.message)
    }

    @Test
    fun anEmptyListWithoutThePermissionExplainsItself() {
        val state = AppStorageUi.loaded(
            access = AppStorageStatus.Access.MISSING,
            appOpMode = 3,
            entries = emptyList(),
            diagnostics = diagnostics(permissionGranted = false, appOpMode = 3)
        )

        assertTrue(state.message!!.contains("آمار مصرف"))
    }

    @Test
    fun aListBuiltFromTheScanIsLabelledAsSuch() {
        val state = AppStorageUi.loaded(
            access = AppStorageStatus.Access.GRANTED,
            appOpMode = 0,
            entries = listOf(AppStorageEntry("com.x", "X", dataBytes = 10)),
            diagnostics = diagnostics(source = "scan")
        )

        assertTrue(state.usedScanFallback)
        assertEquals("اسکن جارو", AppStorageUi.sourceLabel(state.source))
    }

    @Test
    fun theAndroidSourceIsLabelledAsAndroid() {
        assertEquals("اندروید", AppStorageUi.sourceLabel("android"))
    }

    @Test
    fun anUnknownSourceIsNamedInsteadOfBeingHidden() {
        assertEquals("بدون داده", AppStorageUi.sourceLabel("none"))
    }

    @Test
    fun theRejectedAccessHasItsOwnTitle() {
        assertEquals(
            "دسترسی آمار مصرف رد شده",
            AppStorageUi.permissionTitle(AppStorageStatus.Access.REJECTED)
        )
        assertEquals(
            "دسترسی آمار مصرف لازم است",
            AppStorageUi.permissionTitle(AppStorageStatus.Access.MISSING)
        )
    }

    @Test
    fun theRejectedAccessBodyPromisesOnlyTheMedia() {
        val body = AppStorageUi.permissionBody(AppStorageStatus.Access.REJECTED)

        assertTrue(body.contains("مدیا"))
    }

    @Test
    fun thePlatformNoteNamesTheFoldersNoAppCanRead() {
        val note = AppStorageUi.platformNote()

        assertTrue(note.contains("Android/data"))
        assertTrue(note.contains("Android/obb"))
    }

    @Test
    fun theGuideTextNamesBothTaps() {
        val guide = AppStorageUi.guideText()

        assertTrue(guide.contains("تنظیمات"))
        assertTrue(guide.contains("حافظه"))
    }

    @Test
    fun theEmptySearchTextSaysNothingMatched() {
        assertTrue(AppStorageUi.emptySearchText().contains("نتیجه"))
    }
}
