package ir.jaroo.search

import ir.jaroo.ai.cosineSimilarity

data class TagScore(val tag: String, val score: Float)

/**
 * Zero-shot photo labels: compare the photo's embedding with the embedding of
 * each label. No classifier model is needed, and the labels stay editable.
 */
object ZeroShotTagger {

    fun rank(
        image: FloatArray,
        labels: Map<String, FloatArray>,
        threshold: Float = 0.18f,
        maxTags: Int = 5
    ): List<TagScore> {
        if (image.isEmpty() || labels.isEmpty()) return emptyList()
        return labels.map { (tag, vector) -> TagScore(tag, cosineSimilarity(image, vector)) }
            .filter { it.score >= threshold }
            .sortedByDescending { it.score }
            .take(maxTags.coerceAtLeast(1))
    }
}
