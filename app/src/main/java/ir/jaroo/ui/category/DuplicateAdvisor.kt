package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory

/**
 * Turns a duplicate category into a decision: which copy to keep, and which
 * copies are safe to suggest. It is advisory only; nothing is ever selected
 * without the user.
 */
object DuplicateAdvisor {

    data class Advice(
        val keepIds: Set<Long> = emptySet(),
        val suggestedDeleteIds: Set<Long> = emptySet()
    )

    fun advise(files: List<ScannedFile>, tag: String): Advice {
        if (files.isEmpty()) return Advice()

        return when (tag) {
            FileCategory.DUPLICATE_EXACT.name -> adviseExact(files)
            FileCategory.DUPLICATE_NEAR.name -> adviseNear(files)
            else -> Advice()
        }
    }

    /**
     * Exact copies are byte-identical, so the "best" one is the one easiest to
     * keep: a normal gallery path beats an app cache path.
     */
    private fun adviseExact(files: List<ScannedFile>): Advice {
        val groups = files
            .filter { !it.hashFull.isNullOrBlank() }
            .groupBy { it.hashFull!! }

        val keep = mutableSetOf<Long>()
        val remove = mutableSetOf<Long>()
        for ((_, group) in groups) {
            if (group.size < 2) continue
            val best = group.minWithOrNull(
                compareBy(
                    { it.path.contains("/Android/media/") },
                    { it.path.length },
                    { it.id }
                )
            ) ?: continue
            keep += best.id
            group.filter { it.id != best.id }.forEach { remove += it.id }
        }
        return Advice(keep, remove)
    }

    /** Near copies differ, so the larger (higher-resolution) frame wins. */
    private fun adviseNear(files: List<ScannedFile>): Advice {
        val images = files.filter { it.perceptualHash != null }
        if (images.size < 2) return Advice()

        val hashes = images.associate { it.path to it.perceptualHash!! }
        val clusters = ir.jaroo.scan.detect.NearDuplicateDetector.group(hashes)
        if (clusters.isEmpty()) return Advice()

        val byPath = images.associateBy { it.path }
        val keep = mutableSetOf<Long>()
        val remove = mutableSetOf<Long>()
        for (cluster in clusters) {
            val group = cluster.mapNotNull { byPath[it] }
            if (group.size < 2) continue
            val best = group.maxWithOrNull(
                compareBy(
                    { it.sizeBytes },
                    { (it.width ?: 0).toLong() * (it.height ?: 0) },
                    { -it.id }
                )
            ) ?: continue
            keep += best.id
            group.filter { it.id != best.id }.forEach { remove += it.id }
        }
        return Advice(keep, remove)
    }
}
