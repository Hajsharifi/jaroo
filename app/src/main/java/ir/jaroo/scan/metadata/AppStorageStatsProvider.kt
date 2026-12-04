package ir.jaroo.scan.metadata

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import ir.jaroo.util.AppStorageEntry
import java.util.UUID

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
 */
class AppStorageStatsProvider(private val context: Context) {

    data class Result(
        val entries: List<AppStorageEntry>,
        val diagnostics: AppStorageDiagnostics
    ) {
        val permissionGranted: Boolean
            get() = diagnostics.permissionGranted
    }

    fun read(): Result {
        val storageManager = context.getSystemService(StorageStatsManager::class.java)
        val appOps = context.getSystemService(AppOpsManager::class.java)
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

        val volumes = runCatching {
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

        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())

        if (storageManager == null) {
            return Result(
                entries = emptyList(),
                diagnostics = AppStorageDiagnostics(
                    permissionGranted = permissionGranted,
                    appOpMode = appOpMode,
                    appOpLabel = appOpLabel(appOpMode),
                    volumes = volumes,
                    packageCount = packages.size,
                    successCount = 0,
                    failureCount = 0,
                    lastError = "StorageStatsManager در دسترس نیست",
                    usedUuid = "",
                    usedMethod = "none"
                )
            )
        }

        val candidates = buildList {
            volumes.firstOrNull { it.isPrimary && it.uuid.isNotBlank() }
                ?.uuid
                ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                ?.let { add(it) }
            if (none { it == StorageManager.UUID_DEFAULT }) add(StorageManager.UUID_DEFAULT)
        }

        var lastError: String? = null
        var failures = 0
        var usedUuid = ""
        var usedMethod = "none"

        // 1) queryStatsForPackage on each candidate volume.
        for (uuid in candidates) {
            val outcome = queryPackages(storageManager, pm, packages, uuid)
            failures += outcome.failures
            lastError = outcome.lastError ?: lastError
            if (outcome.entries.isNotEmpty()) {
                return Result(
                    entries = outcome.entries,
                    diagnostics = AppStorageDiagnostics(
                        permissionGranted = permissionGranted || appOpMode == AppOpsManager.MODE_ALLOWED,
                        appOpMode = appOpMode,
                        appOpLabel = appOpLabel(appOpMode),
                        volumes = volumes,
                        packageCount = packages.size,
                        successCount = outcome.entries.size,
                        failureCount = failures,
                        lastError = lastError,
                        usedUuid = uuid.toString(),
                        usedMethod = "queryStatsForPackage"
                    )
                )
            }
        }

        // 2) Fallback to queryStatsForUid on the first candidate.
        val fallbackUuid = candidates.firstOrNull() ?: StorageManager.UUID_DEFAULT
        val uidOutcome = queryUids(storageManager, pm, packages, fallbackUuid)
        failures += uidOutcome.failures
        lastError = uidOutcome.lastError ?: lastError
        if (uidOutcome.entries.isNotEmpty()) {
            usedUuid = fallbackUuid.toString()
            usedMethod = "queryStatsForUid"
        }

        return Result(
            entries = uidOutcome.entries,
            diagnostics = AppStorageDiagnostics(
                permissionGranted = permissionGranted || appOpMode == AppOpsManager.MODE_ALLOWED,
                appOpMode = appOpMode,
                appOpLabel = appOpLabel(appOpMode),
                volumes = volumes,
                packageCount = packages.size,
                successCount = uidOutcome.entries.size,
                failureCount = failures,
                lastError = lastError,
                usedUuid = usedUuid,
                usedMethod = usedMethod
            )
        )
    }

    private data class QueryOutcome(
        val entries: List<AppStorageEntry>,
        val failures: Int,
        val lastError: String?
    )

    private fun queryPackages(
        manager: StorageStatsManager,
        pm: PackageManager,
        packages: List<android.content.pm.PackageInfo>,
        uuid: UUID
    ): QueryOutcome {
        val entries = mutableListOf<AppStorageEntry>()
        var failures = 0
        var lastError: String? = null
        val user = Process.myUserHandle()

        for (pkg in packages) {
            val app = pkg.applicationInfo ?: continue
            try {
                val stats = manager.queryStatsForPackage(uuid, pkg.packageName, user)
                val label = runCatching { pm.getApplicationLabel(app).toString() }
                    .getOrDefault(pkg.packageName)
                entries += AppStorageEntry(
                    packageName = pkg.packageName,
                    label = label,
                    dataBytes = stats.dataBytes,
                    cacheBytes = stats.cacheBytes,
                    appBytes = stats.appBytes
                )
            } catch (t: Throwable) {
                failures++
                lastError = "${t.javaClass.simpleName}: ${t.message ?: "بدون پیام"}"
            }
        }
        return QueryOutcome(entries, failures, lastError)
    }

    private fun queryUids(
        manager: StorageStatsManager,
        pm: PackageManager,
        packages: List<android.content.pm.PackageInfo>,
        uuid: UUID
    ): QueryOutcome {
        val entries = mutableListOf<AppStorageEntry>()
        var failures = 0
        var lastError: String? = null

        for (pkg in packages) {
            val app = pkg.applicationInfo ?: continue
            try {
                val stats = manager.queryStatsForUid(uuid, app.uid)
                val label = runCatching { pm.getApplicationLabel(app).toString() }
                    .getOrDefault(pkg.packageName)
                entries += AppStorageEntry(
                    packageName = pkg.packageName,
                    label = label,
                    dataBytes = stats.dataBytes,
                    cacheBytes = stats.cacheBytes,
                    appBytes = stats.appBytes
                )
            } catch (t: Throwable) {
                failures++
                lastError = "${t.javaClass.simpleName}: ${t.message ?: "بدون پیام"}"
            }
        }
        return QueryOutcome(entries, failures, lastError)
    }

    private fun appOpLabel(mode: Int): String = when (mode) {
        AppOpsManager.MODE_ALLOWED -> "allowed"
        AppOpsManager.MODE_IGNORED -> "ignored"
        AppOpsManager.MODE_DEFAULT -> "default"
        AppOpsManager.MODE_FOREGROUND -> "foreground"
        else -> "unknown($mode)"
    }
}
