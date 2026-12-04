package ir.jaroo.scan.metadata

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The fast half of the app-storage read: the usage-access state, which the
 * screen has to show before the slow size query finishes.
 */
class AppStorageAccessTest {

    @Before
    fun setUp() {
        // android.os.Process is a stub in unit tests, so the uid is faked.
        mockkStatic(android.os.Process::class)
        every { android.os.Process.myUid() } returns 12345
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun contextWith(
        permissionGranted: Boolean,
        appOpMode: Int
    ): Context {
        val context = mockk<Context>(relaxed = true)
        every { context.packageName } returns "ir.jaroo"
        every { context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) } returns
            if (permissionGranted) {
                PackageManager.PERMISSION_GRANTED
            } else {
                PackageManager.PERMISSION_DENIED
            }
        val appOps = mockk<AppOpsManager>(relaxed = true)
        every {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                12345,
                "ir.jaroo"
            )
        } returns appOpMode
        every { context.getSystemService(AppOpsManager::class.java) } returns appOps
        return context
    }

    @Test
    fun aGrantedPermissionIsReportedAsGranted() {
        val access = AppStorageStatsProvider(contextWith(true, AppOpsManager.MODE_ALLOWED)).checkAccess()

        assertTrue(access.permissionGranted)
        assertEquals(AppOpsManager.MODE_ALLOWED, access.appOpMode)
        assertEquals("allowed", access.appOpLabel)
    }

    @Test
    fun aRefusedUsageAccessKeepsItsOwnMode() {
        val access = AppStorageStatsProvider(contextWith(false, AppOpsManager.MODE_IGNORED)).checkAccess()

        assertFalse(access.permissionGranted)
        assertEquals(AppOpsManager.MODE_IGNORED, access.appOpMode)
        assertEquals("ignored", access.appOpLabel)
    }

    @Test
    fun anUnknownModeIsNamedInsteadOfBeingHidden() {
        val access = AppStorageStatsProvider(contextWith(false, 42)).checkAccess()

        assertEquals("unknown(42)", access.appOpLabel)
    }

    @Test
    fun aMissingAppOpsServiceDoesNotCrashTheCheck() {
        val context = mockk<Context>(relaxed = true)
        every { context.packageName } returns "ir.jaroo"
        every { context.checkSelfPermission(any()) } returns PackageManager.PERMISSION_DENIED
        every { context.getSystemService(AppOpsManager::class.java) } returns null

        val access = AppStorageStatsProvider(context).checkAccess()

        assertFalse(access.permissionGranted)
        assertEquals(AppOpsManager.MODE_DEFAULT, access.appOpMode)
    }
}
