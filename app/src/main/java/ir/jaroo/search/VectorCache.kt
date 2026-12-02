package ir.jaroo.search

import ir.jaroo.data.db.entity.SemanticVector

/** A vector decoded once, reused across queries until the index changes. */
data class DecodedVector(
    val item: SemanticVector,
    val vector: FloatArray
)

/**
 * Caches decoded vectors so a query does not decode the whole index again.
 *
 * The signature is the set of paths plus each vector's indexedAt time: adding,
 * removing or re-indexing a file changes it. Paths are used instead of object
 * identity because Room builds new row objects on every query.
 */
class VectorCache {

    private var signature: List<Pair<String, Long>>? = null
    private var decoded: List<DecodedVector> = emptyList()

    @Synchronized
    fun get(items: List<SemanticVector>): List<DecodedVector> {
        val current = items.map { it.path to it.indexedAt }
        if (current == signature) return decoded

        decoded = items.map { DecodedVector(it, VectorCodec.decode(it.vector)) }
        signature = current
        return decoded
    }

    @Synchronized
    fun invalidate() {
        signature = null
        decoded = emptyList()
    }
}
