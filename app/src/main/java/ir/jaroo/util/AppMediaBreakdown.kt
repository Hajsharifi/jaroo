package ir.jaroo.util

/** The kinds of media an app keeps under `Android/media/<pkg>`. */
enum class MediaType { IMAGE, VIDEO, AUDIO, DOCUMENT, OTHER }

/**
 * Splits the media of other apps by type, so "WhatsApp is 8 GB" becomes
 * "6 GB video, 2 GB photos".
 */
object AppMediaBreakdown {

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "amr", "flac")
    private val documentExtensions = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt")

    fun typeOf(path: String): MediaType {
        val extension = path.substringAfterLast('.', "").lowercase()
        return when (extension) {
            in imageExtensions -> MediaType.IMAGE
            in videoExtensions -> MediaType.VIDEO
            in audioExtensions -> MediaType.AUDIO
            in documentExtensions -> MediaType.DOCUMENT
            else -> MediaType.OTHER
        }
    }

    /** Bytes per package, then per media type. */
    fun byPackage(files: List<OtherAppMedia.FileSize>): Map<String, Map<MediaType, Long>> {
        val result = LinkedHashMap<String, MutableMap<MediaType, Long>>()
        files.forEach { file ->
            val packageName = OtherAppMedia.packageNameOf(file.path) ?: return@forEach
            val type = typeOf(file.path)
            val perType = result.getOrPut(packageName) { LinkedHashMap() }
            perType[type] = (perType[type] ?: 0L) + file.sizeBytes
        }
        return result
    }

    fun total(files: List<OtherAppMedia.FileSize>): Long = files.sumOf { it.sizeBytes }

    fun totalOf(perType: Map<MediaType, Long>): Long = perType.values.sum()

    fun label(type: MediaType): String = when (type) {
        MediaType.IMAGE -> "عکس"
        MediaType.VIDEO -> "ویدیو"
        MediaType.AUDIO -> "صدا"
        MediaType.DOCUMENT -> "سند"
        MediaType.OTHER -> "سایر"
    }
}
