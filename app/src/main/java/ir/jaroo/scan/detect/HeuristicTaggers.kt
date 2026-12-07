package ir.jaroo.scan.detect

import ir.jaroo.scan.FileKind
import ir.jaroo.scan.FileKinds

/** Recommendation categories the scanner can assign to a file. */
enum class FileCategory {
    DUPLICATE_EXACT,
    DUPLICATE_NEAR,
    BLURRY,
    OLD_SCREENSHOT,
    LARGE_FILE,
    LARGE_VIDEO,
    OLD_VIDEO,
    LARGE_AUDIO,
    OLD_DOWNLOAD,
    OLD_ARCHIVE,
    INSTALLED_APK,
    OTHER_APP_MEDIA,
    EMPTY_FOLDER
}

/** Thresholds used by [HeuristicTaggers]. All ages are in days. */
data class TagConfig(
    val screenshotMaxAgeDays: Int = 30,
    val downloadMaxAgeDays: Int = 90,
    val archiveMaxAgeDays: Int = 180,
    val largeFileBytes: Long = 100L * 1024 * 1024,
    val largeVideoBytes: Long = 200L * 1024 * 1024,
    val oldVideoMaxAgeDays: Int = 365,
    val largeAudioBytes: Long = 50L * 1024 * 1024,
    val blurThreshold: Double = 80.0,
    val ownPackageName: String = "ir.jaroo"
)

/**
 * Pure, deterministic rule engine: given a file and its metadata, decide which
 * recommendation categories apply. No Android dependencies, so every rule is
 * unit-testable.
 */
object HeuristicTaggers {

    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v")

    fun tagsFor(
        file: ir.jaroo.scan.RawFile,
        meta: ir.jaroo.scan.metadata.FileMeta?,
        nowMs: Long,
        config: TagConfig,
        installedPackages: Set<String>,
        blurScore: Double? = null,
        apkPackageResolver: (String) -> String? = { null }
    ): Set<FileCategory> {
        val tags = mutableSetOf<FileCategory>()
        val path = file.path
        val lowerPath = path.lowercase()
        val name = file.name
        val lowerName = name.lowercase()
        val ageDays = ((nowMs - file.lastModifiedEpochMs) / DAY_MS).coerceAtLeast(0)

        if (isScreenshot(lowerPath, lowerName, meta) && ageDays >= config.screenshotMaxAgeDays) {
            tags += FileCategory.OLD_SCREENSHOT
        }

        if (isUnderDownload(lowerPath) && ageDays >= config.downloadMaxAgeDays) {
            tags += FileCategory.OLD_DOWNLOAD
        }

        if (FileKinds.of(name, meta?.mimeType) == FileKind.ARCHIVE &&
            ageDays >= config.archiveMaxAgeDays
        ) {
            tags += FileCategory.OLD_ARCHIVE
        }

        if (file.sizeBytes >= config.largeFileBytes) {
            tags += FileCategory.LARGE_FILE
        }

        if (isVideo(lowerName, meta) && file.sizeBytes >= config.largeVideoBytes) {
            tags += FileCategory.LARGE_VIDEO
        }

        // A video nobody opened for a year is a strong "you probably don't need
        // this" signal, even when it is not huge.
        if (isVideo(lowerName, meta) && ageDays >= config.oldVideoMaxAgeDays) {
            tags += FileCategory.OLD_VIDEO
        }

        if (FileKinds.of(name, meta?.mimeType) == FileKind.AUDIO &&
            file.sizeBytes >= config.largeAudioBytes
        ) {
            tags += FileCategory.LARGE_AUDIO
        }

        if (lowerName.endsWith(".apk")) {
            val pkg = apkPackageResolver(path)
            if (pkg != null && pkg in installedPackages) {
                tags += FileCategory.INSTALLED_APK
            }
        }

        if (isOtherAppMedia(path)) {
            tags += FileCategory.OTHER_APP_MEDIA
        }

        if (blurScore != null && isCameraPhoto(lowerPath, lowerName, meta) &&
            blurScore < config.blurThreshold
        ) {
            tags += FileCategory.BLURRY
        }

        return tags
    }

    fun isScreenshot(lowerPath: String, lowerName: String, meta: ir.jaroo.scan.metadata.FileMeta?): Boolean {
        if (lowerPath.contains("/screenshot")) return true
        if (lowerName.startsWith("screenshot") || lowerName.startsWith("screen_shot")) return true
        if (lowerName.contains("screenshot")) return true
        // Heuristic: exact screen-ish aspect ratio with no camera metadata is too
        // weak to trust on its own, so require a filename hint as above.
        return false
    }

    fun isUnderDownload(lowerPath: String): Boolean =
        lowerPath.contains("/download/") || lowerPath.contains("/downloads/")

    fun isVideo(lowerName: String, meta: ir.jaroo.scan.metadata.FileMeta?): Boolean {
        val mime = meta?.mimeType
        if (mime != null && mime.startsWith("video/")) return true
        val ext = lowerName.substringAfterLast('.', "")
        return ext in videoExtensions
    }

    fun isCameraPhoto(
        lowerPath: String,
        lowerName: String,
        meta: ir.jaroo.scan.metadata.FileMeta?
    ): Boolean {
        val mime = meta?.mimeType
        val looksImage = (mime?.startsWith("image/") == true) ||
            lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
            lowerName.endsWith(".png") || lowerName.endsWith(".heic") ||
            lowerName.endsWith(".webp")
        if (!looksImage) return false
        if (isScreenshot(lowerPath, lowerName, meta)) return false
        if (lowerPath.contains("/download/")) return false
        // Camera folders are the usual DCIM paths; other media is not scored.
        return lowerPath.contains("/dcim/") || lowerPath.contains("/camera/")
    }

    fun isOtherAppMedia(path: String): Boolean {
        val marker = "/android/media/"
        val lower = path.lowercase()
        val idx = lower.indexOf(marker)
        if (idx < 0) return false
        val rest = path.substring(idx + marker.length)
        val pkg = rest.substringBefore('/')
        return pkg.isNotEmpty() && pkg != TagConfig().ownPackageName
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000
}