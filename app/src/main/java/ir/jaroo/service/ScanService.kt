package ir.jaroo.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.IBinder
import android.provider.MediaStore
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.DataStoreScanProgressStore
import ir.jaroo.scan.FileEnumerator
import ir.jaroo.scan.PackageManagerApkInspector
import ir.jaroo.scan.ScanConfig
import ir.jaroo.scan.ScanCoordinator
import ir.jaroo.scan.ScanPhase
import ir.jaroo.scan.ScanProgress
import ir.jaroo.scan.ScanProgressBus
import ir.jaroo.scan.ScanProgressStore
import ir.jaroo.scan.detect.DefaultFileHasherWrapper
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.AndroidMediaMetadataReader
import ir.jaroo.util.hasAllFilesAccess
import ir.jaroo.widget.CompactWidgetProvider
import ir.jaroo.widget.StorageWidgetProvider
import ir.jaroo.widget.WidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs one storage scan as a foreground service with a percentage notification.
 *
 * A low battery pauses the scan instead of cancelling it: the same session is
 * kept, so starting again continues where it stopped. Only the explicit cancel
 * action marks the session cancelled.
 */
class ScanService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cancelled = AtomicBoolean(false)
    private val pausedForBattery = AtomicBoolean(false)
    private var job: Job? = null
    private lateinit var db: JarooDatabase

    private var lastSnapshot: ScanProgress? = null
    private var lastSavedPercent = Int.MIN_VALUE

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
        cancelled.set(false)
        pausedForBattery.set(false)
        lastSavedPercent = Int.MIN_VALUE
        lastSnapshot = null

        db = DatabaseModule.provideDatabase(this)
        val settings = SettingsRepository(this)
        val progressStore = DataStoreScanProgressStore(settings)
        ScanNotifications.ensureChannel(this)
        ScanNotifications.ensureResultChannel(this)
        startForeground(
            ScanNotifications.NOTIFICATION_ID,
            ScanNotifications.progressNotification(
                context = this,
                percent = 0,
                filesSeen = 0,
                currentPath = null,
                paused = false,
                cancelAction = cancelPendingIntent()
            )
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
                    archiveMaxAgeDays = settings.archiveMaxAgeDays.first(),
                    largeFileBytes = settings.largeFileThreshold.first(),
                    blurThreshold = settings.blurThreshold.first().toDouble()
                )

                val sessionId = resumableSessionId(scanRepo)
                val latest = scanRepo.getLatestSession()
                val previousSession = if (latest?.isCompleted == true) {
                    latest
                } else {
                    scanRepo.getPreviousSession()
                }
                val previousFiles = previousSession
                    ?.let { fileRepo.getAllFilesBySession(it.id) }
                    ?.associateBy { it.path }
                    .orEmpty()

                val coordinator = ScanCoordinator(
                    enumerator = FileEnumerator(config),
                    config = config,
                    tagConfig = tagConfig,
                    fileRepository = fileRepo,
                    scanRepository = scanRepo,
                    metadataReader = AndroidMediaMetadataReader(),
                    hasher = DefaultFileHasherWrapper,
                    emptyFolderRepository = EmptyFolderRepository(db),
                    apkInspector = PackageManagerApkInspector(this@ScanService),
                    isCancelled = { cancelled.get() || batteryWantsPause() }
                )

                val result = coordinator.scan(
                    sessionId = sessionId,
                    previousFiles = previousFiles,
                    estimatedTotalFiles = { estimateFileCount() },
                    onProgress = { snapshot -> publish(snapshot, progressStore) }
                )

                if (result.completed) {
                    // A finished scan must not look resumable on the next launch.
                    runCatching { settings.clearScanProgress() }
                    // Keep the current and the previous session; older ones only
                    // duplicate rows and make every query slower.
                    runCatching {
                        scanRepo.pruneSessions(
                            currentSessionId = sessionId,
                            keepSessions = 10,
                            keepFileRows = 2
                        )
                    }
                }

                if (cancelled.get() || pausedForBattery.get()) {
                    publish(stoppedSnapshot(result), progressStore, force = true)
                }

                val duplicateGroups = if (result.completed) {
                    runCatching { scanRepo.countDuplicateGroupsBySession(sessionId) }
                        .getOrDefault(0)
                } else {
                    0
                }
                finish(
                    result.filesSeen,
                    result.bytesScanned,
                    null,
                    duplicateGroups,
                    result.completed
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                // A coroutine cancel is not a scan failure: save the pause point
                // and let the cancellation propagate.
                lastSnapshot?.let { publish(it.copy(paused = true), progressStore, force = true) }
                throw e
            } catch (t: Throwable) {
                finish(0, 0, t.message)
            } finally {
                stopSelf()
            }
        }
    }

    private suspend fun resumableSessionId(scanRepo: ScanRepository): Long {
        val latest = scanRepo.getLatestSession()
        // A cancelled or paused session is still resumable: its rows let the
        // next pass reuse hashes instead of hashing the whole gallery again.
        return if (latest != null && !latest.isCompleted) {
            latest.id
        } else {
            scanRepo.createSession(ScanSession(startedAt = System.currentTimeMillis()))
        }
    }

    private fun stoppedSnapshot(result: ir.jaroo.scan.ScanResult): ScanProgress {
        val previous = lastSnapshot
        return if (previous != null) {
            previous.copy(paused = true)
        } else {
            ScanProgress(
                filesSeen = result.filesSeen,
                bytesScanned = result.bytesScanned,
                phase = ScanPhase.METADATA,
                paused = true
            )
        }
    }

    private fun publish(progress: ScanProgress, store: ScanProgressStore, force: Boolean = false) {
        lastSnapshot = progress
        ScanProgressBus.publish(progress)
        updateNotification(progress)

        val percent = progress.overallPercent.toInt()
        if (force || percent != lastSavedPercent) {
            lastSavedPercent = percent
            scope.launch { runCatching { store.save(progress) } }
        }
    }

    private fun estimateFileCount(): Int = runCatching {
        val projection = arrayOf(MediaStore.Files.FileColumns._ID)
        contentResolver
            .query(MediaStore.Files.getContentUri("external"), projection, null, null, null)
            ?.use { it.count } ?: 0
    }.getOrDefault(0)

    private fun batteryWantsPause(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return false
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val pause = BatteryGuard.shouldPause(level, bm.isCharging)
        if (pause) pausedForBattery.set(true)
        return pause
    }

    private fun updateNotification(progress: ScanProgress) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            ScanNotifications.NOTIFICATION_ID,
            ScanNotifications.progressNotification(
                context = this,
                percent = progress.overallPercent.toInt(),
                filesSeen = progress.filesSeen,
                currentPath = progress.currentPath,
                paused = progress.paused,
                cancelAction = cancelPendingIntent()
            )
        )
    }

    private fun finish(
        filesSeen: Int,
        bytesScanned: Long,
        error: String?,
        duplicateGroups: Int = 0,
        completed: Boolean = false
    ) {
        if (error == null && completed) {
            WidgetSnapshot.save(this, filesSeen, bytesScanned, System.currentTimeMillis())
        }
        StorageWidgetProvider.updateAll(this)
        CompactWidgetProvider.updateAll(this)
        val manager = getSystemService(NotificationManager::class.java)
        // The persistent progress notification must not outlive the scan.
        manager?.cancel(ScanNotifications.NOTIFICATION_ID)
        val notification = if (error != null) {
            ScanNotifications.failedNotification(this, error)
        } else {
            ScanNotifications.finishedNotification(
                context = this,
                filesSeen = filesSeen,
                bytesScanned = bytesScanned,
                duplicateGroups = duplicateGroups,
                openDuplicates = if (duplicateGroups > 0) duplicatesPendingIntent() else null
            )
        }
        manager?.notify(ScanNotifications.NOTIFICATION_ID + 1, notification)
    }

    private fun duplicatesPendingIntent(): PendingIntent {
        val intent = Intent(this, ir.jaroo.MainActivity::class.java)
            .putExtra(ir.jaroo.MainActivity.EXTRA_ROUTE, "category/DUPLICATE_EXACT")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            this,
            2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /**
     * Android 15 limits dataSync foreground services. Pause instead of letting
     * the system kill the process so the session stays resumable.
     */
    override fun onTimeout(startId: Int) {
        pauseForSystemTimeout()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        pauseForSystemTimeout()
    }

    private fun pauseForSystemTimeout() {
        pausedForBattery.set(true)
        cancelled.set(true)
        job?.cancel()
        stopSelf()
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
