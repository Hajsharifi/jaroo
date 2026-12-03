package ir.jaroo.storage

enum class ApkStatus {
    NOT_INSTALLED,
    NEWER,
    SAME,
    OLDER,
    DIFFERENT_SIGNER
}

/** Compares an APK on disk with the installed package without installing it. */
object ApkComparison {

    fun compare(
        installedVersionCode: Long?,
        apkVersionCode: Long,
        installedSigner: String?,
        apkSigner: String?
    ): ApkStatus {
        if (installedVersionCode == null) return ApkStatus.NOT_INSTALLED
        if (!installedSigner.isNullOrBlank() && !apkSigner.isNullOrBlank() &&
            !installedSigner.equals(apkSigner, ignoreCase = true)
        ) {
            return ApkStatus.DIFFERENT_SIGNER
        }
        return when {
            apkVersionCode > installedVersionCode -> ApkStatus.NEWER
            apkVersionCode == installedVersionCode -> ApkStatus.SAME
            else -> ApkStatus.OLDER
        }
    }
}
