package ir.jaroo.scan.metadata

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Process
import android.os.storage.StorageManager
import ir.jaroo.util.AppStorageEntry

/**
 * Reads per-app app/data/cache sizes.
 *
 * `PACKAGE_USAGE_STATS` is an app-op, not a normal runtime permission. The
 * previous version treated the first SecurityException from any package as
 * "permission missing", which made the whole screen look broken even after the
 * user granted access. Now the app-op is checked directly and each package is
 * queried independently.
 */
class AppStorageStatsProvider(private val context: Context) {

    data class Result(
        val entries: List<AppStorageEntry>,
        val permissionGranted: Boolean,
        val appOpAllowed: Boolean,
        val failures: Int
    )

    fun read(): Result {
        val manager = context.getSystemService(StorageStatsManager::class.java)
            ?: return Result(emptyList(), false, false, 0)
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val appOpAllowed = runCatching {
            appOps?.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)

        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
        val user = Process.myUserHandle()
        val entries = mutableListOf<AppStorageEntry>()
        var failures = 0

        for (pkg in packages) {
            val app = pkg.applicationInfo ?: continue
            val stats = try {
                manager.queryStatsForPackage(
                    StorageManager.UUID_DEFAULT,
                    pkg.packageName,
                    user
                )
            } catch (t: SecurityException) {
                failures++
                continue
            } catch (t: Throwable) {
                failures++
                continue
            }
            val label = runCatching { pm.getApplicationLabel(app).toString() }
                .getOrDefault(pkg.packageName)
            entries += AppStorageEntry(
                packageName = pkg.packageName,
                label = label,
                dataBytes = stats.dataBytes,
                cacheBytes = stats.cacheBytes,
                appBytes = stats.appBytes
            )
        }

        // A granted app-op is the source of truth. If it is allowed but every
        // query failed, the screen shows an empty-state instead of a false
        // "permission missing" card.
        val granted = appOpAllowed || entries.isNotEmpty()
        return Result(
            entries = entries,
            permissionGranted = granted,
            appOpAllowed = appOpAllowed,
            failures = failures
        )
    }
}
