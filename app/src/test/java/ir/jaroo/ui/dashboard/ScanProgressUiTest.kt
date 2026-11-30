package ir.jaroo.ui.dashboard

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.scan.ScanPhase
import ir.jaroo.scan.ScanProgressBus
import ir.jaroo.scan.ScanProgressCalculator
import ir.jaroo.service.ScanNotifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanProgressUiTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ScanProgressBus.reset()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        ScanProgressBus.reset()
    }

    @Test
    fun dashboardShowsLivePercentageWhileScanning() = runBlocking {
        val vm = DashboardViewModel(ApplicationProvider.getApplicationContext<Application>())

        ScanProgressBus.publish(
            ScanProgressCalculator.at(
                phase = ScanPhase.METADATA, fraction = 0.5f, filesSeen = 10,
                totalFiles = 40, bytesScanned = 0L, currentPath = "/a.jpg"
            )
        )

        val state = withTimeout(2_000) { vm.state.first { it.progress != null } }
        assertEquals(true, state.scanning)
        assertNotNull(state.progress)
        assertEquals(25f, state.progress!!.overallPercent, 0.01f)
        assertEquals(40, state.progress!!.totalFiles)
    }

    @Test
    fun pausedProgressIsNotShownAsScanningButKeepsItsPercentage() = runBlocking {
        val vm = DashboardViewModel(ApplicationProvider.getApplicationContext<Application>())

        ScanProgressBus.publish(
            ScanProgressCalculator.at(
                phase = ScanPhase.TAGGING, fraction = 0.5f, filesSeen = 30,
                totalFiles = 60, bytesScanned = 0L, currentPath = null, paused = true
            )
        )

        val state = withTimeout(2_000) { vm.state.first { it.progress?.paused == true } }
        assertEquals(false, state.scanning)
        assertEquals(89f, state.progress!!.overallPercent, 0.01f)
    }

    @Test
    fun notificationTextUsesPersianDigitsAndPercent() {
        val text = ScanNotifications.progressText(
            percent = 45,
            filesSeen = 120,
            currentPath = "/storage/emulated/0/DCIM/a.jpg"
        )
        assertTrue("percent missing: $text", text.contains("۴۵٪"))
        assertTrue("count missing: $text", text.contains("۱۲۰"))
        assertTrue("file name missing: $text", text.contains("a.jpg"))
    }
}
