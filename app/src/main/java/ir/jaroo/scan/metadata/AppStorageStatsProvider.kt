package ir.jaroo.scan.metadata

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import ir.jaroo.util.AppStorageEntry
import ir.jaroo.util.AppStorageMerger
import ir.jaroo.util.AppStorageVolumes
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

data class AppStorageVolume(
    val description: String,
    val uuid: String,
    val isPrimary: Boolean,
    val state: String
)

/** What one queried storage volume answered, so a wrong volume is visible. */
data class AppStorageVolumeStat(
    val uuid: String,
    val kind: String,
    val packagesOk: Int,
    val packagesFailed: Int,
    val totalBytes: Long,
    val lastError: String?
)

data class AppStorageDiagnostics(
    val permissionGranted: Boolean,
    val appOpMode: Int,
    val appOpLabel: String,
    val volumes: List<AppStorageVolume>,
    val volumeStats: List<AppStorageVolumeStat> = emptyList(),
    val packageCount: Int,
    val successCount: Int,
    val failureCount: Int,
    val lastError: String?,
    val usedUuid: String,
    val usedMethod: String,
    /** Where the numbers came from: `android` or `scan`. */
    val source: String = "android"
)

/**
 * Reads per-app app/data/cache sizes and records exactly what happened, so a
 * device that blocks StorageStatsManager can be diagnosed instead of guessed.
 *
 * An app's real footprint lives in two places: its private data on the
 * internal volume, and its media under `Android/media/<pkg>` on the volume
 * that hosts the shared storage. Android only reports each half for the
 * volume it belongs to, so both volumes are queried and the results are added
 * together per package.
 */
class AppStorageStatsProvider(private val context: Context) {

    /** How many packages are queried at the same time. */
    private val parallelism = 4

    /** The usage-access state, cheap enough to show before the slow read. */
    data class Access(
        val permissionGranted: Boolean,
        val appOpMode: Int,
        val appOpLabel: String
    )

    data class Result(
        val entries: List<AppStorageEntry>,
        val diagnostics: AppStorageDiagnostics
    ) {
        val permissionGranted: Boolean
            get() = diagnostics.permissionGranted

        /** `android` when the numbers came from Android, `scan` otherwise. */
        val source: String
            get() = diagnostics.source
    }

    fun checkAccess(): Access {        val appOps = context.getSystemService(AppOpsManager::class.java)
        val permissionGranted = context.checkSelfPermission(
            Manifest.permission.PACKAGE_USAGE_STATS
        ) == PackageManager.PERMISSION_GRANTED
        val appOpMode = runCatching {
            appOps?.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            ) ?: AppOpsManager.MODE_DEFAULT
        }.getOrDefault(AppOpsManager.MODE_DEFAULT)
        return Access(
            permissionGranted = permissionGranted,
            appOpMode = appOpMode,
            appOpLabel = appOpLabel(appOpMode)
        )
    }

    /**
     * Last time each package was used, in epoch ms.
     *
     * Uses the same usage-access permission the sizes need. A package with no
     * record is simply absent, never guessed.
     */
    fun readUsage(nowMs: Long = System.currentTimeMillis()): Map<String, Long> {
        val manager = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
            ?: return emptyMap()
        val begin = nowMs - 2L * 365 * 24 * 60 * 60 * 1000
        return runCatching {
            manager.queryUsageStats(
                android.app.usage.UsageStatsManager.INTERVAL_YEARLY,
                begin,
                nowMs
            ).orEmpty()
                .groupBy { it.packageName }
                .mapValues { (_, stats) -> stats.maxOf { it.lastTimeUsed } }
        }.getOrDefault(emptyMap())
    }

    fun read(): Result {
        val access = checkAccess()
        val volumes = readVolumes()
        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())

        val storageManager = context.getSystemService(StorageStatsManager::class.java)
        if (storageManager == null) {
            return Result(
                entries = emptyList(),
                diagnostics = diagnostics(
                    access = access,
                    volumes = volumes,
                    volumeStats = emptyList(),
                    packageCount = packages.size,
                    successCount = 0,
                    failureCount = 0,
                    lastError = "StorageStatsManager در دسترس نیست",
                    usedUuid = "",
                    usedMethod = "none",
                    source = "none"
                )
            )
        }

        val candidates = AppStorageVolumes.candidates(
            primaryVolumeUuid = volumes.firstOrNull { it.isPrimary && it.uuid.isNotBlank() }?.uuid,
            sharedStorageUuid = sharedStorageUuid()
        )

        val perVolume = LinkedHashMap<String, List<AppStorageEntry>>()
        val volumeStats = mutableListOf<AppStorageVolumeStat>()
        var failures = 0
        var lastError: String? = null
        var uidFallbackUsed = false
        var packageQueryUsed = false

        val executor = Executors.newFixedThreadPool(parallelism)
        try {
            candidates.forEach { candidate ->
                val uuid = runCatching { UUID.fromString(candidate.uuid) }.getOrNull()
                if (uuid == null) {
                    volumeStats += AppStorageVolumeStat(
                        uuid = candidate.uuid,
                        kind = candidate.kind.name.lowercase(),
                        packagesOk = 0,
                        packagesFailed = 0,
                        totalBytes = 0,
                        lastError = "شناسهٔ حجم نامعتبر است"
                    )
                    return@forEach
                }
                val outcome = queryPackages(storageManager, pm, packages, uuid, executor)
                perVolume[candidate.uuid] = outcome.entries
                volumeStats += AppStorageVolumeStat(
                    uuid = candidate.uuid,
                    kind = candidate.kind.name.lowercase(),
                    packagesOk = outcome.entries.count { it.totalBytes > 0 },
                    packagesFailed = outcome.failures,
                    totalBytes = outcome.entries.sumOf { it.totalBytes },
                    lastError = outcome.lastError
                )
                failures += outcome.failures
                lastError = outcome.lastError ?: lastError
                packageQueryUsed = packageQueryUsed || outcome.packageQueryUsed
                uidFallbackUsed = uidFallbackUsed || outcome.uidFallbackUsed
            }
        } finally {
            executor.shutdown()
        }

        val merged = AppStorageMerger.merge(perVolume)
        val androidHasBytes = merged.any { it.totalBytes > 0 }

        if (androidHasBytes) {
            return Result(
                entries = merged,
                diagnostics = diagnostics(
                    access = access,
                    volumes = volumes,
                    volumeStats = volumeStats,
                    packageCount = packages.size,
                    successCount = merged.count { it.totalBytes > 0 },
                    failureCount = failures,
                    lastError = lastError,
                    usedUuid = candidates.joinToString(",") { it.uuid },
                    usedMethod = when {
                        packageQueryUsed -> "queryStatsForPackage"
                        uidFallbackUsed -> "queryStatsForUid"
                        else -> "none"
                    },
                    source = "android"
                )
            )
        }

        // Android told us nothing usable: fall back to the media the other apps
        // keep in the shared storage, which Jaroo can read on its own.
        val scanTotals = runCatching { OtherAppMediaScanner().scan() }.getOrDefault(emptyMap())
        val scanEntries = scanTotals.map { (packageName, bytes) ->
            AppStorageEntry(
                packageName = packageName,
                label = labelOf(pm, packageName),
                dataBytes = bytes
            )
        }

        return Result(
            entries = scanEntries,
            diagnostics = diagnostics(
                access = access,
                volumes = volumes,
                volumeStats = volumeStats,
                packageCount = packages.size,
                successCount = scanEntries.size,
                failureCount = failures,
                lastError = lastError ?: "اندروید اندازهٔ اپ‌ها را برنگرداند",
                usedUuid = candidates.joinToString(",") { it.uuid },
                usedMethod = if (scanEntries.isEmpty()) "none" else "scan",
                source = if (scanEntries.isEmpty()) "none" else "scan"
            )
        )
    }

    private fun diagnostics(
        access: Access,
        volumes: List<AppStorageVolume>,
        volumeStats: List<AppStorageVolumeStat>,
        packageCount: Int,
        successCount: Int,
        failureCount: Int,
        lastError: String?,
        usedUuid: String,
        usedMethod: String,
        source: String
    ) = AppStorageDiagnostics(
        permissionGranted = access.permissionGranted,
        appOpMode = access.appOpMode,
        appOpLabel = access.appOpLabel,
        volumes = volumes,
        volumeStats = volumeStats,
        packageCount = packageCount,
        successCount = successCount,
        failureCount = failureCount,
        lastError = lastError,
        usedUuid = usedUuid,
        usedMethod = usedMethod,
        source = source
    )

    private fun readVolumes(): List<AppStorageVolume> = runCatching {
        val manager = context.getSystemService(StorageManager::class.java)
        manager?.storageVolumes.orEmpty().map { volume ->
            AppStorageVolume(
                description = runCatching { volume.getDescription(context) }
                    .getOrDefault(volume.uuid ?: "?"),
                uuid = volume.uuid ?: "",
                isPrimary = volume.isPrimary,
                state = volume.state
            )
        }
    }.getOrDefault(emptyList())

    /** The volume that hosts the shared storage, where app media lives. */
    private fun sharedStorageUuid(): String? {
        val manager = context.getSystemService(StorageManager::class.java) ?: return null
        val external = Environment.getExternalStorageDirectory() ?: return null
        return runCatching { manager.getUuidForPath(external).toString() }.getOrNull()
    }

    private data class QueryOutcome(
        val entries: List<AppStorageEntry>,
        val failures: Int,
        val lastError: String?,
        val packageQueryUsed: Boolean,
        val uidFallbackUsed: Boolean
    )

    /**
     * Queries every package on one volume.
     *
     * The per-package query is tried first; the uid query is only a fallback
     * for the packages the platform refuses to answer by name.
     */
    private fun queryPackages(
        manager: StorageStatsManager,
        pm: PackageManager,
        packages: List<PackageInfo>,
        uuid: UUID,
        executor: ExecutorService
    ): QueryOutcome {
        val entries = Collections.synchronizedList(mutableListOf<AppStorageEntry>())
        val failures = AtomicInteger(0)
        val lastError = AtomicReference<String?>(null)
        val packageQueryUsed = AtomicInteger(0)
        val uidFallbackUsed = AtomicInteger(0)
        val user = Process.myUserHandle()

        val futures = packages.map { pkg ->
            executor.submit {
                val app = pkg.applicationInfo ?: return@submit
                val label = runCatching { pm.getApplicationLabel(app).toString() }
                    .getOrDefault(pkg.packageName)
                try {
                    val stats = manager.queryStatsForPackage(uuid, pkg.packageName, user)
                    packageQueryUsed.incrementAndGet()
                    entries += AppStorageEntry(
                        packageName = pkg.packageName,
                        label = label,
                        dataBytes = stats.dataBytes,
                        cacheBytes = stats.cacheBytes,
                        appBytes = stats.appBytes
                    )
                } catch (first: Throwable) {
                    try {
                        val stats = manager.queryStatsForUid(uuid, app.uid)
                        uidFallbackUsed.incrementAndGet()
                        entries += AppStorageEntry(
                            packageName = pkg.packageName,
                            label = label,
                            dataBytes = stats.dataBytes,
                            cacheBytes = stats.cacheBytes,
                            appBytes = stats.appBytes
                        )
                    } catch (second: Throwable) {
                        failures.incrementAndGet()
                        lastError.set(
                            "${first.javaClass.simpleName}: ${first.message ?: "بدون پیام"}"
                        )
                    }
                }
            }
        }
        futures.forEach { future -> await(future) }

        return QueryOutcome(
            entries = entries.toList(),
            failures = failures.get(),
            lastError = lastError.get(),
            packageQueryUsed = packageQueryUsed.get() > 0,
            uidFallbackUsed = uidFallbackUsed.get() > 0
        )
    }

    /** Waits for one query, without letting a stuck call hang the screen. */
    private fun await(future: Future<*>) {
        runCatching { future.get(30, TimeUnit.SECONDS) }
            .onFailure { runCatching { future.cancel(true) } }
    }

    private fun labelOf(pm: PackageManager, packageName: String): String = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    private fun appOpLabel(mode: Int): String = when (mode) {
        AppOpsManager.MODE_ALLOWED -> "allowed"
        AppOpsManager.MODE_IGNORED -> "ignored"
        AppOpsManager.MODE_ERRORED -> "errored"
        AppOpsManager.MODE_DEFAULT -> "default"
        AppOpsManager.MODE_FOREGROUND -> "foreground"
        else -> "unknown($mode)"
    }
}
