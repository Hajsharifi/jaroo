package ir.jaroo.scan

/** What a scanned file is, independent of the recommendation categories. */
enum class FileKind {
    PHOTO,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    APK,
    OTHER
}

/**
 * The one place that decides a file's kind.
 *
 * A known MIME type wins because it describes the content, not the name. When
 * the MIME is missing (documents and archives are usually not read through the
 * media reader) the extension decides. Everything unknown is [FileKind.OTHER]
 * rather than a guess.
 */
object FileKinds {

    fun of(name: String, mimeType: String?): FileKind {
        val mime = mimeType?.lowercase().orEmpty()
        when {
            mime.startsWith("image/") -> return FileKind.PHOTO
            mime.startsWith("video/") -> return FileKind.VIDEO
            mime.startsWith("audio/") -> return FileKind.AUDIO
            mime == "application/vnd.android.package-archive" -> return FileKind.APK
            mime == "application/pdf" -> return FileKind.DOCUMENT
            mime in ARCHIVE_MIME_TYPES -> return FileKind.ARCHIVE
        }

        return when (name.substringAfterLast('.', "").lowercase()) {
            in PHOTO_EXTENSIONS -> FileKind.PHOTO
            in VIDEO_EXTENSIONS -> FileKind.VIDEO
            in AUDIO_EXTENSIONS -> FileKind.AUDIO
            in DOCUMENT_EXTENSIONS -> FileKind.DOCUMENT
            in ARCHIVE_EXTENSIONS -> FileKind.ARCHIVE
            in APK_EXTENSIONS -> FileKind.APK
            else -> FileKind.OTHER
        }
    }

    private val PHOTO_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "heic", "heif", "gif",
        "bmp", "tif", "tiff", "avif", "dng", "raw"
    )

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v",
        "ts", "flv", "wmv"
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus",
        "amr", "wma", "mid", "midi"
    )

    private val DOCUMENT_EXTENSIONS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "rtf", "odt", "ods", "odp", "csv", "md",
        "epub", "html", "htm", "xml", "json"
    )

    private val ARCHIVE_EXTENSIONS = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "jar"
    )

    private val APK_EXTENSIONS = setOf("apk", "apks", "xapk")

    private val ARCHIVE_MIME_TYPES = setOf(
        "application/zip",
        "application/x-rar-compressed",
        "application/x-7z-compressed",
        "application/gzip",
        "application/x-tar"
    )
}
