package ir.jaroo.scan

import android.content.Context

/**
 * The small amount of package-manager knowledge the scanner needs.
 *
 * Kept behind an interface so the scanner stays unit-testable without a real
 * PackageManager, and so an unreadable APK never fails a scan.
 */
interface ApkInspector {
    fun installedPackages(): Set<String>
    fun packageName(apkPath: String): String?
}

class PackageManagerApkInspector(private val context: Context) : ApkInspector {

    override fun installedPackages(): Set<String> =
        context.packageManager.getInstalledPackages(0)
            .mapTo(mutableSetOf()) { it.packageName }

    override fun packageName(apkPath: String): String? = runCatching {
        context.packageManager.getPackageArchiveInfo(apkPath, 0)?.packageName
    }.getOrNull()
}
