package ir.jaroo.search

import ir.jaroo.ai.cosineSimilarity
import ir.jaroo.data.db.entity.SemanticVector

/** What the user wants to see in the results grid. */
enum class SearchKind(val storageValue: String) {
    ALL(""),
    PHOTO("PHOTO"),
    VIDEO("VIDEO"),
    AUDIO("AUDIO");

    fun matches(kind: String): Boolean =
        this == ALL || kind.equals(storageValue, ignoreCase = true)
}

data class RankedResult(
    val item: SemanticVector,
    val score: Float
) {
    /** 0..100 for display; never claims more certainty than cosine gives. */
    val percent: Int
        get() = (score.coerceIn(0f, 1f) * 100f).toInt()
}

/**
 * Brute-force cosine ranking. A personal gallery is tens of thousands of
 * 256-dimensional vectors at most, where a linear scan is faster than any index
 * and has no recall surprises.
 */
object SearchRanker {

    fun rank(
        query: FloatArray,
        items: List<SemanticVector>,
        kind: SearchKind = SearchKind.ALL,
        limit: Int = 60,
        minScore: Float = 0.12f
    ): List<RankedResult> {
        if (query.isEmpty() || items.isEmpty()) return emptyList()
        val scored = ArrayList<RankedResult>(items.size)
        for (item in items) {
            if (!kind.matches(item.kind)) continue
            val score = cosineSimilarity(query, VectorCodec.decode(item.vector))
            if (score >= minScore) scored += RankedResult(item, score)
        }
        scored.sortByDescending { it.score }
        return if (scored.size > limit) scored.subList(0, limit) else scored
    }
}
