package ir.jaroo

import android.app.Application
import android.util.Log
import ir.jaroo.trash.TrashManager
import ir.jaroo.service.PeriodicScanScheduler
import ir.jaroo.service.TrashReminderScheduler
import ir.jaroo.service.WeeklyReportScheduler
import ir.jaroo.util.CrashReporter
import ir.jaroo.widget.CompactWidgetProvider
import ir.jaroo.widget.StorageWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class JarooApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        StorageWidgetProvider.updateAll(this)
        CompactWidgetProvider.updateAll(this)
        TrashReminderScheduler.schedule(this)
        WeeklyReportScheduler.schedule(this)
        PeriodicScanScheduler.schedule(this)

        // Finish or undo any trash move/restore/purge that a crash interrupted,
        // before the user sees a list that disagrees with the disk. Off the main
        // thread: this opens the database and stats a few files.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repaired = TrashManager.create(this@JarooApp).recover()
                if (repaired > 0) {
                    Log.i(TAG, "trash recovery repaired $repaired entries")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // Recovery must never stop the app from starting.
                Log.w(TAG, "trash recovery failed", t)
            }
        }
    }

    private companion object {
        const val TAG = "JarooApp"
    }
}
