package ir.jaroo.ai

import ir.jaroo.util.normalizePersian

/**
 * Keyword matching that does not fire inside unrelated words.
 *
 * Short tokens like "mb", "gb" and "تار" used to match "number", "digit" and
 * "تاریخ". Those tokens now require a non-letter boundary; longer phrases keep
 * plain substring matching so Persian suffixes still work.
 */
object KeywordMatcher {

    private val BOUNDARY_WORDS = setOf("mb", "gb", "kb", "تار", "apk", "rar", "7z")

    fun contains(text: String, keyword: String): Boolean {
        val normalizedText = normalizePersian(text)
        val normalizedKeyword = normalizePersian(keyword)
        if (normalizedKeyword.isEmpty()) return false
        if (normalizedKeyword !in BOUNDARY_WORDS) {
            return normalizedText.contains(normalizedKeyword)
        }
        val pattern = Regex(
            "(^|[^\\p{L}])${Regex.escape(normalizedKeyword)}([^\\p{L}]|$)"
        )
        return pattern.containsMatchIn(normalizedText)
    }
}
