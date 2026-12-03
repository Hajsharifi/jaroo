package ir.jaroo.photo

import ir.jaroo.ai.cosineSimilarity
import ir.jaroo.data.db.entity.FaceSample
import ir.jaroo.search.VectorCodec

/**
 * Greedy centroid clustering for face embeddings. It is O(faces × clusters),
 * which is fine for a personal gallery and avoids an O(n²) pairwise pass.
 */
object FaceClusterer {

    fun cluster(samples: List<FaceSample>, threshold: Float = 0.6f): Map<Long, Int> {
        val centroids = mutableListOf<FloatArray>()
        val counts = mutableListOf<Int>()
        val assignment = mutableMapOf<Long, Int>()

        for (sample in samples) {
            val vector = VectorCodec.decode(sample.vector)
            if (vector.isEmpty()) continue

            var bestIndex = -1
            var bestScore = -1f
            for (index in centroids.indices) {
                val score = cosineSimilarity(vector, centroids[index])
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }

            if (bestIndex >= 0 && bestScore >= threshold) {
                assignment[sample.id] = bestIndex
                val centroid = centroids[bestIndex]
                val count = counts[bestIndex]
                val size = minOf(centroid.size, vector.size)
                for (i in 0 until size) {
                    centroid[i] = (centroid[i] * count + vector[i]) / (count + 1)
                }
                counts[bestIndex] = count + 1
            } else {
                val id = centroids.size
                centroids += vector.copyOf()
                counts += 1
                assignment[sample.id] = id
            }
        }
        return assignment
    }
}
