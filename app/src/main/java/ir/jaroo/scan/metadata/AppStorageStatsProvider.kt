package ir.jaroo.scan.metadata

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.storage.StorageManager
import ir.jaroo.util.AppStorageEntry

/**
 * Reads per-app data/cache sizes. Android gates this behind the
 * PACKAGE_USAGE_STATS app-op, so a missing grant is reported instead of being
 * mistaken for "every app uses zero bytes".
 */
class AppStorageStatsProvider(private val context: Context) {

    data class Result(
        val entries: List<AppStorageEntry>,
        val permissionGranted: Boolean
    )

    fun read(): Result {
        val manager = context.getSystemService(StorageStatsManager::class.java)
            ?: return Result(emptyList(), false)
        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
        val entries = mutableListOf<AppStorageEntry>()
        var granted = true

        for (pkg in packages) {
            val app = pkg.applicationInfo ?: continue
            val stats = try {
                manager.queryStatsForUid(StorageManager.UUID_DEFAULT, app.uid)
            } catch (t: SecurityException) {
                granted = false
                break
            } catch (t: Throwable) {
                continue
            }
            val label = runCatching { pm.getApplicationLabel(app).toString() }
                .getOrDefault(pkg.packageName)
            entries += AppStorageEntry(
                packageName = pkg.packageName,
                label = label,
                dataBytes = stats.dataBytes,
                cacheBytes = stats.cacheBytes
            )
        }
        return Result(entries, granted)
    }
}
