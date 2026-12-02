package ir.jaroo.documents

import android.content.Context
import android.content.pm.PackageManager

data class ApkDetails(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val installed: Boolean,
    val signerSha256: String?
)

/**
 * Reads an APK's manifest and signing certificate without installing it.
 *
 * `GET_SIGNING_CERTIFICATES` is available from API 28 and the app's minSdk is
 * 31, so the modern signing info is always present. Any unreadable or corrupt
 * APK returns null instead of failing the preview.
 */
class ApkDetailsReader(private val context: Context) {

    fun read(path: String): ApkDetails? = runCatching {
        val manager = context.packageManager
        val archive = manager.getPackageArchiveInfo(
            path,
            PackageManager.GET_SIGNING_CERTIFICATES
        ) ?: return@runCatching null

        val packageName = archive.packageName
        val signer = archive.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()

        ApkDetails(
            packageName = packageName,
            versionName = archive.versionName,
            versionCode = archive.longVersionCode,
            installed = runCatching {
                manager.getPackageInfo(packageName, 0)
            }.isSuccess,
            signerSha256 = signer?.let { Hashes.sha256Hex(it) }
        )
    }.getOrNull()
}
