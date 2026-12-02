package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.scan.detect.NearDuplicateDetector

/** One cluster of copies with the copy the advisor recommends keeping. */
data class DuplicateGroupView(
    val members: List<ScannedFile>,
    val keepId: Long
) {
    val bytes: Long
        get() = members.sumOf { it.sizeBytes }

    val keep: ScannedFile?
        get() = members.firstOrNull { it.id == keepId }
}

/**
 * Builds exact and near-duplicate clusters for the grouped category view.
 *
 * The keep rule is the same one the advisor used before this view existed:
 * exact copies prefer a normal gallery path, near copies prefer the larger
 * (higher-resolution) frame. Grouping is pure so it is easy to test.
 */
object DuplicateGroups {

    fun build(files: List<ScannedFile>, tag: String): List<DuplicateGroupView> = when (tag) {
        FileCategory.DUPLICATE_EXACT.name -> exact(files)
        FileCategory.DUPLICATE_NEAR.name -> near(files)
        else -> emptyList()
    }

    private fun exact(files: List<ScannedFile>): List<DuplicateGroupView> =
        files
            .filter { !it.hashFull.isNullOrBlank() }
            .groupBy { it.hashFull!! }
            .values
            .filter { it.size >= 2 }
            .map { group ->
                val keep = group.minWithOrNull(
                    compareBy(
                        { it.path.contains("/Android/media/") },
                        { it.path.length },
                        { it.id }
                    )
                ) ?: group.first()
                DuplicateGroupView(members = group, keepId = keep.id)
            }
            .sortedByDescending { it.bytes }

    private fun near(files: List<ScannedFile>): List<DuplicateGroupView> {
        val images = files.filter { it.perceptualHash != null }
        if (images.size < 2) return emptyList()

        val hashes = images.associate { it.path to it.perceptualHash!! }
        val byPath = images.associateBy { it.path }

        return NearDuplicateDetector.group(hashes)
            .mapNotNull { cluster ->
                cluster.mapNotNull { byPath[it] }.takeIf { it.size >= 2 }
            }
            .map { group ->
                val keep = group.maxWithOrNull(
                    compareBy(
                        { it.sizeBytes },
                        { (it.width ?: 0).toLong() * (it.height ?: 0) },
                        { -it.id }
                    )
                ) ?: group.first()
                DuplicateGroupView(members = group, keepId = keep.id)
            }
            .sortedByDescending { it.bytes }
    }
}
