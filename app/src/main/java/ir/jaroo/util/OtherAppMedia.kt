package ir.jaroo.util

/**
 * The media other apps keep under `Android/media`, grouped by owning package.
 *
 * On Android 11+ the platform no longer hands this data to a normal app through
 * MediaStore, but the files themselves stay readable with all-files access, so
 * this is the fallback that still works without the usage-access permission.
 */
object OtherAppMedia {

    private const val MEDIA_SEGMENT = "/Android/media/"

    /** One media file and its size. */
    data class FileSize(val path: String, val sizeBytes: Long)

    /** The package that owns the media, or null when the path is not app media. */
    fun packageNameOf(path: String): String? {
        val index = path.indexOf(MEDIA_SEGMENT)
        if (index < 0) return null
        val rest = path.substring(index + MEDIA_SEGMENT.length)
        val name = rest.substringBefore('/')
        return name.takeIf { it.isNotBlank() }
    }

    /** Total bytes per owning package, ignoring anything outside `Android/media`. */
    fun aggregateByPackage(files: List<FileSize>): Map<String, Long> {
        val totals = LinkedHashMap<String, Long>()
        files.forEach { file ->
            val packageName = packageNameOf(file.path) ?: return@forEach
            totals[packageName] = (totals[packageName] ?: 0L) + file.sizeBytes
        }
        return totals
    }
}
