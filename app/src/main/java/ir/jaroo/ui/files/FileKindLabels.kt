package ir.jaroo.ui.files

/** Persian label for a stored [ir.jaroo.scan.FileKind] name. */
fun fileKindLabel(kind: String?): String = when (kind) {
    "PHOTO" -> "عکس"
    "VIDEO" -> "ویدیو"
    "AUDIO" -> "صدا"
    "DOCUMENT" -> "سند"
    "ARCHIVE" -> "آرشیو"
    "APK" -> "APK"
    else -> "سایر"
}
