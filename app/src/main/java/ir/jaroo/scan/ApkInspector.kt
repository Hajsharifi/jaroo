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
    fun installedVersionCode(packageName: String): Long?
    fun apkVersionCode(apkPath: String): Long?

    /** True only when the installed app is at least as new as this APK. */
    fun isInstalledAndCurrent(apkPath: String): Boolean {
        val pkg = packageName(apkPath) ?: return false
        val installed = installedVersionCode(pkg) ?: return false
        val apk = apkVersionCode(apkPath) ?: return false
        return installed >= apk
    }
}

class PackageManagerApkInspector(private val context: Context) : ApkInspector {

    override fun installedPackages(): Set<String> =
        context.packageManager.getInstalledPackages(0)
            .mapTo(mutableSetOf()) { it.packageName }

    override fun packageName(apkPath: String): String? = runCatching {
        context.packageManager.getPackageArchiveInfo(apkPath, 0)?.packageName
    }.getOrNull()

    override fun installedVersionCode(packageName: String): Long? = runCatching {
        context.packageManager.getPackageInfo(packageName, 0).longVersionCode
    }.getOrNull()

    override fun apkVersionCode(apkPath: String): Long? = runCatching {
        context.packageManager.getPackageArchiveInfo(apkPath, 0)?.longVersionCode
    }.getOrNull()
}
