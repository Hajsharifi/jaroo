package ir.jaroo.util

/**
 * Recent search queries, newest first. Kept pure so the dedupe and cap rules
 * are covered without DataStore.
 */
object SearchHistory {

    const val MAX = 8

    fun add(existing: List<String>, query: String, max: Int = MAX): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return existing
        val without = existing.filterNot { it.equals(clean, ignoreCase = true) }
        return (listOf(clean) + without).take(max.coerceAtLeast(1))
    }

    fun remove(existing: List<String>, query: String): List<String> =
        existing.filterNot { it.equals(query, ignoreCase = true) }
}
