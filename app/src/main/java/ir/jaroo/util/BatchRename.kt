package ir.jaroo.util

/** One planned rename. */
data class RenameStep(
    val path: String,
    val newName: String
)

/**
 * Plans a batch rename of files to `<prefix>-<number>.<ext>`.
 *
 * The result is a plan only; nothing touches the disk until the caller applies
 * it. Names already on disk, or already produced by this plan, are never
 * reused, so a batch cannot overwrite a file the user did not pick.
 */
object BatchRename {

    /** Maximum number of files a single batch will touch. */
    const val MAX_FILES = 500

    /**
     * @param files the files to rename, in display order.
     * @param prefix the name prefix, e.g. "IMG_2026"; may not be blank.
     * @param existingNames names already present in the target directory, used
     *   to avoid overwriting something the user did not pick.
     */
    fun plan(
        files: List<Pair<String, String>>, // (path, name)
        prefix: String,
        existingNames: Set<String> = emptySet()
    ): List<RenameStep> {
        val clean = prefix.trim()
        if (clean.isEmpty()) return emptyList()
        val taken = existingNames.map { it.lowercase() }.toMutableSet()
        val steps = mutableListOf<RenameStep>()
        for ((path, name) in files.take(MAX_FILES)) {
            val ext = name.substringAfterLast('.', "").lowercase()
            var n = 1
            while (true) {
                val base = "$clean-${n.toString().padStart(3, '0')}"
                val candidate = if (ext.isEmpty()) base else "$base.$ext"
                val key = candidate.lowercase()
                if (key !in taken) {
                    if (!candidate.equals(name, ignoreCase = true)) {
                        steps += RenameStep(path = path, newName = candidate)
                    }
                    taken += key
                    break
                }
                n++
            }
        }
        return steps
    }
}
