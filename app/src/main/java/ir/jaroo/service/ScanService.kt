package ir.jaroo.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.IBinder
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.FileEnumerator
import ir.jaroo.scan.ScanConfig
import ir.jaroo.scan.ScanCoordinator
import ir.jaroo.scan.detect.DefaultFileHasherWrapper
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.AndroidMediaMetadataReader
import ir.jaroo.util.hasAllFilesAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs one storage scan as a foreground service with a progress notification
 * and a cancel action.
 */
class ScanService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cancelled = AtomicBoolean(false)
    private var job: Job? = null
    private lateinit var db: JarooDatabase

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelled.set(true)
                job?.cancel()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> startScan()
        }
        return START_NOT_STICKY
    }

    private fun startScan() {
        if (job?.isActive == true) return

        db = DatabaseModule.provideDatabase(this)
        val settings = SettingsRepository(this)
        ScanNotifications.ensureChannel(this)
        startForeground(
            ScanNotifications.NOTIFICATION_ID,
            ScanNotifications.progressNotification(this, 0, null, cancelPendingIntent())
        )

        job = scope.launch {
            try {
                if (!hasAllFilesAccess()) {
                    finish(filesSeen = 0, bytesScanned = 0L, error = "no_permission")
                    return@launch
                }

                val fileRepo = FileRepository(db)
                val scanRepo = ScanRepository(db)

                val config = ScanConfig(
                    rootPath = android.os.Environment.getExternalStorageDirectory().absolutePath,
                    excludedPaths = settings.excludedPaths.first(),
                    includeHidden = settings.includeHiddenFiles.first(),
                    minFileSizeBytes = settings.minFileSize.first()
                )
                val tagConfig = TagConfig(
                    screenshotMaxAgeDays = settings.screenshotMaxAgeDays.first(),
                    downloadMaxAgeDays = settings.downloadMaxAgeDays.first(),
                    largeFileBytes = settings.largeFileThreshold.first(),
                    blurThreshold = settings.blurThreshold.first().toDouble()
                )

                val sessionId = scanRepo.createSession(
                    ScanSession(startedAt = System.currentTimeMillis())
                )

                val coordinator = ScanCoordinator(
                    enumerator = FileEnumerator(config),
                    config = config,
                    tagConfig = tagConfig,
                    fileRepository = fileRepo,
                    scanRepository = scanRepo,
                    metadataReader = AndroidMediaMetadataReader(),
                    hasher = DefaultFileHasherWrapper,
                    isCancelled = { cancelled.get() || shouldPauseForBattery() }
                )

                val result = coordinator.scan(sessionId) { progress ->
                    updateNotification(progress.filesSeen, progress.currentPath)
                }

                finish(result.filesSeen, result.bytesScanned, null)
            } catch (t: Throwable) {
                finish(0, 0, t.message)
            } finally {
                stopSelf()
            }
        }
    }

    private fun shouldPauseForBattery(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return false
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = bm.isCharging
        return BatteryGuard.shouldPause(level, charging)
    }

    private fun updateNotification(filesSeen: Int, path: String?) {
        val manager = getSystemService(android.app.NotificationManager::class.java) ?: return
        manager.notify(
            ScanNotifications.NOTIFICATION_ID,
            ScanNotifications.progressNotification(this, filesSeen, path, cancelPendingIntent())
        )
    }

    private fun finish(filesSeen: Int, bytesScanned: Long, error: String?) {
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager?.notify(
            ScanNotifications.NOTIFICATION_ID + 1,
            ScanNotifications.finishedNotification(this, filesSeen, bytesScanned)
        )
    }

    private fun cancelPendingIntent(): PendingIntent {
        val intent = Intent(this, ScanService::class.java).setAction(ACTION_CANCEL)
        return PendingIntent.getService(
            this,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CANCEL = "ir.jaroo.action.CANCEL_SCAN"
        const val ACTION_START = "ir.jaroo.action.START_SCAN"

        fun start(context: Context) {
            val intent = Intent(context, ScanService::class.java).setAction(ACTION_START)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }
    }
}