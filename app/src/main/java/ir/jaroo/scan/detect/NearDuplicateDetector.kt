package ir.jaroo.scan.detect

/**
 * Groups near-identical images by Hamming distance between dHash values.
 *
 * Clustering is complete-linkage: every member of a cluster must be within
 * [maxDistance] of every other member. The old transitive union-find could
 * chain A~B and B~C into one group even when A and C were far apart, which is
 * dangerous when the group is offered for deletion.
 */
object NearDuplicateDetector {

    fun group(
        hashes: Map<String, Long>,
        maxDistance: Int = 3
    ): List<List<String>> {
        if (hashes.size < 2) return emptyList()

        val remaining = hashes.keys.toMutableList()
        val clusters = mutableListOf<List<String>>()

        while (remaining.isNotEmpty()) {
            val seed = remaining.removeAt(0)
            val cluster = mutableListOf(seed)

            val iterator = remaining.iterator()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                val closeToEveryMember = cluster.all { member ->
                    PerceptualHash.distance(
                        hashes.getValue(member),
                        hashes.getValue(candidate)
                    ) <= maxDistance
                }
                if (closeToEveryMember) {
                    cluster += candidate
                    iterator.remove()
                }
            }

            if (cluster.size > 1) clusters += cluster
        }

        return clusters
    }
}
