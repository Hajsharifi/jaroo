package ir.jaroo.util

/**
 * Converts ASCII digits (0-9) to Persian/Arabic-Indic digits (۰-۹).
 * Keeps all other characters unchanged (separators, letters, symbols).
 */
fun String.toPersianDigits(): String {
    val persianDigits = "۰۱۲۳۴۵۶۷۸۹"
    val sb = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            sb.append(persianDigits[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

/**
 * Extension on Long to convert to Persian digits string.
 */
fun Long.toPersianDigits(): String = this.toString().toPersianDigits()

/** Extension on Int to convert to Persian digits string. */
fun Int.toPersianDigits(): String = this.toString().toPersianDigits()

/**
 * Formats a byte count into a human-readable Persian string (B, KB, MB, GB, TB).
 */
fun Long.formatBytes(): String {
    return when {
        this < 1024 -> "${this.toPersianDigits()} بایت"
        this < 1024L * 1024 -> "${(this / 1024).toPersianDigits()} کیلوبایت"
        this < 1024L * 1024 * 1024 -> "${(this / (1024 * 1024)).toPersianDigits()} مگابایت"
        this < 1024L * 1024 * 1024 * 1024 -> "${(this / (1024 * 1024 * 1024)).toPersianDigits()} گیگابایت"
        else -> "${(this / (1024L * 1024 * 1024 * 1024)).toPersianDigits()} ترابایت"
    }
}

/**
 * Formats a byte count with one decimal place for larger units.
 */
fun Long.formatBytesPrecise(): String {
    return when {
        this < 1024 -> "${this.toPersianDigits()} بایت"
        this < 1024L * 1024 -> "${String.format("%.1f", this / 1024.0).toPersianDigits()} کیلوبایت"
        this < 1024L * 1024 * 1024 -> "${String.format("%.1f", this / (1024.0 * 1024)).toPersianDigits()} مگابایت"
        this < 1024L * 1024 * 1024 * 1024 -> "${String.format("%.1f", this / (1024.0 * 1024 * 1024)).toPersianDigits()} گیگابایت"
        else -> "${String.format("%.1f", this / (1024.0 * 1024 * 1024 * 1024)).toPersianDigits()} ترابایت"
    }
}