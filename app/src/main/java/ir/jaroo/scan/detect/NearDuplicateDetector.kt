package ir.jaroo.scan.detect

/** Groups near-identical images by Hamming distance between dHash values. */
object NearDuplicateDetector {

    /**
     * Returns clusters of file ids whose perceptual hashes are within
     * [maxDistance] of each other (transitively). Clusters with a single member
     * are omitted.
     */
    fun group(
        hashes: Map<String, Long>,
        maxDistance: Int = 5
    ): List<List<String>> {
        if (hashes.size < 2) return emptyList()

        val ids = hashes.keys.toList()
        val parent = IntArray(ids.size) { it }

        fun find(x: Int): Int {
            var i = x
            while (parent[i] != i) {
                parent[i] = parent[parent[i]]
                i = parent[i]
            }
            return i
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[ra] = rb
        }

        for (i in ids.indices) {
            val hi = hashes.getValue(ids[i])
            for (j in i + 1 until ids.size) {
                val hj = hashes.getValue(ids[j])
                if (PerceptualHash.distance(hi, hj) <= maxDistance) union(i, j)
            }
        }

        val clusters = LinkedHashMap<Int, MutableList<String>>()
        for (i in ids.indices) {
            clusters.getOrPut(find(i)) { mutableListOf() }.add(ids[i])
        }

        return clusters.values.filter { it.size > 1 }
    }
}