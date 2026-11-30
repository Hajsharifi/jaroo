package ir.jaroo.scan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanProgressStoreTest {

    @Test
    fun roundTripsTheLastSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DataStoreScanProgressStore(SettingsRepository(context))
        store.clear()
        assertNull(store.load())

        val progress = ScanProgressCalculator.at(
            phase = ScanPhase.HASHING,
            fraction = 0.5f,
            filesSeen = 12,
            totalFiles = 40,
            bytesScanned = 999L,
            currentPath = "/storage/emulated/0/DCIM/a.jpg",
            paused = true
        )
        store.save(progress)

        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals(ScanPhase.HASHING, loaded!!.phase)
        assertEquals(12, loaded.filesSeen)
        assertEquals(40, loaded.totalFiles)
        assertEquals(999L, loaded.bytesScanned)
        assertEquals("/storage/emulated/0/DCIM/a.jpg", loaded.currentPath)
        assertEquals(true, loaded.paused)
        assertEquals(progress.overallPercent, loaded.overallPercent, 0.01f)
    }

    @Test
    fun clearRemovesTheSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DataStoreScanProgressStore(SettingsRepository(context))
        store.save(
            ScanProgressCalculator.at(ScanPhase.TAGGING, 0.2f, 3, 10, 0L, null)
        )

        store.clear()

        assertNull(store.load())
    }
}
