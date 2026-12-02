package ir.jaroo.util

/**
 * Normalises Persian text for search: Arabic yeh/kaf become Persian, the
 * zero-width non-joiner becomes a space, and repeated whitespace collapses.
 * Latin text is lowercased so English filenames match case-insensitively.
 */
private val WHITESPACE = Regex("\\s+")

fun normalizePersian(value: String): String =
    value.lowercase()
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('\u200c', ' ')
        .replace(WHITESPACE, " ")
        .trim()
