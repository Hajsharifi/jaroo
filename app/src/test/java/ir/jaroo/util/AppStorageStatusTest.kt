package ir.jaroo.util

import android.app.AppOpsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the app-storage screen has to tell the user, and why. */
class AppStorageStatusTest {

    @Test
    fun aGrantedPermissionMeansTheUserHasToDoNothing() {
        assertEquals(
            AppStorageStatus.Access.GRANTED,
            AppStorageStatus.access(permissionGranted = true, appOpMode = AppOpsManager.MODE_DEFAULT)
        )
    }

    @Test
    fun anAllowedAppOpCountsAsGrantedEvenIfThePermissionCheckSaysNo() {
        assertEquals(
            AppStorageStatus.Access.GRANTED,
            AppStorageStatus.access(permissionGranted = false, appOpMode = AppOpsManager.MODE_ALLOWED)
        )
    }

    @Test
    fun aRejectedUsageAccessIsNotTheSameAsAMissingOne() {
        assertEquals(
            AppStorageStatus.Access.REJECTED,
            AppStorageStatus.access(permissionGranted = false, appOpMode = AppOpsManager.MODE_IGNORED)
        )
    }

    @Test
    fun anErroredUsageAccessIsTreatedAsRejected() {
        assertEquals(
            AppStorageStatus.Access.REJECTED,
            AppStorageStatus.access(permissionGranted = false, appOpMode = AppOpsManager.MODE_ERRORED)
        )
    }

    @Test
    fun aMissingPermissionAsksForIt() {
        assertEquals(
            AppStorageStatus.Access.MISSING,
            AppStorageStatus.access(permissionGranted = false, appOpMode = AppOpsManager.MODE_DEFAULT)
        )
    }

    @Test
    fun aRejectedUsageAccessIsExplainedInPersian() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.REJECTED,
            hasEntries = false,
            usedScanFallback = false
        )

        assertTrue(message!!.contains("رد شده"))
    }

    @Test
    fun aMissingPermissionAsksForTheUsageAccessSetting() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.MISSING,
            hasEntries = false,
            usedScanFallback = false
        )

        assertTrue(message!!.contains("آمار مصرف"))
    }

    @Test
    fun anEmptyListWithoutThePermissionExplainsThatNothingCameBack() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.GRANTED,
            hasEntries = false,
            usedScanFallback = false
        )

        assertTrue(message!!.contains("برنگرداند"))
    }

    @Test
    fun aListBuiltFromTheScanSaysSoInsteadOfBlamingAndroid() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.GRANTED,
            hasEntries = false,
            usedScanFallback = true
        )

        assertTrue(message!!.contains("اسکن"))
    }

    @Test
    fun noMessageIsNeededWhenThereAreEntries() {
        assertNull(
            AppStorageStatus.message(
                access = AppStorageStatus.Access.GRANTED,
                hasEntries = true,
                usedScanFallback = false
            )
        )
    }

    @Test
    fun scanEntriesSayThatOnlyMediaCouldBeRead() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.MISSING,
            hasEntries = true,
            usedScanFallback = true
        )

        assertTrue(message!!.contains("مدیا"))
    }

    @Test
    fun aRejectedAccessAlsoExplainsTheScanFallback() {
        val message = AppStorageStatus.message(
            access = AppStorageStatus.Access.REJECTED,
            hasEntries = true,
            usedScanFallback = true
        )

        assertTrue(message!!.contains("مدیا"))
        assertTrue(message!!.contains("اسکن"))
    }
}
