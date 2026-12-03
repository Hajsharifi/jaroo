package ir.jaroo.photo

enum class PhotoSource {
    SCREENSHOT,
    CAMERA,
    DOWNLOAD,
    OTHER
}

/** Classifies a photo from its path, name and EXIF camera make. */
object PhotoSourceClassifier {

    fun classify(path: String, name: String, cameraMake: String?): PhotoSource {
        val lowerPath = path.lowercase()
        val lowerName = name.lowercase()
        if (lowerPath.contains("/screenshot") ||
            lowerName.startsWith("screenshot") ||
            lowerName.startsWith("screen_shot") ||
            lowerName.contains("screenshot")
        ) {
            return PhotoSource.SCREENSHOT
        }
        if (!cameraMake.isNullOrBlank() || lowerPath.contains("/dcim/camera")) {
            return PhotoSource.CAMERA
        }
        if (lowerPath.contains("/download")) return PhotoSource.DOWNLOAD
        return PhotoSource.OTHER
    }
}
