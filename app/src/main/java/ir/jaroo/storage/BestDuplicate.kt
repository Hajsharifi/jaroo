package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile

/**
 * Picks the copy worth keeping in a duplicate group. Sharpness matters most,
 * then resolution, then file size; a bigger file is usually less compressed.
 */
object BestDuplicate {

    fun best(files: List<ScannedFile>): ScannedFile? = files.maxByOrNull { score(it) }

    fun score(file: ScannedFile): Double {
        val sharpness = ((file.blurScore ?: 0.0) / 200.0).coerceIn(0.0, 1.0)
        val pixels = ((file.width ?: 0).toLong() * (file.height ?: 0)).coerceAtLeast(0L)
        val resolution = (pixels / 12_000_000.0).coerceIn(0.0, 1.0)
        val size = (file.sizeBytes / 4_000_000.0).coerceIn(0.0, 1.0)
        return sharpness * 50.0 + resolution * 30.0 + size * 20.0
    }
}
