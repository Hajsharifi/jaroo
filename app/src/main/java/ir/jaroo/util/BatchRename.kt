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
 * it. Names that would collide inside the same directory are skipped so one
 * bad entry can never clobber another.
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
        var index = 0
        for ((path, name) in files.take(MAX_FILES)) {
            val ext = name.substringAfterLast('.', "").lowercase()
            val stem = if (ext.isEmpty()) name else name.substringBeforeLast('.')
            val base = "${clean}-${(index + 1).toString().padStart(3, '0')}"
            var candidate = if (ext.isEmpty()) base else "$base.$ext"
            var n = 0
            while (candidate.lowercase() in taken) {
                n++
                candidate = if (ext.isEmpty()) "$base-$n" else "$base-$n.$ext"
            }
            // The original file is in the same folder; keep it allowed if the name is unchanged.
            if (candidate.equals(name, ignoreCase = true)) {
                index++
                continue
            }
            taken += candidate.lowercase()
            steps += RenameStep(path = path, newName = candidate)
            index++
        }
        return steps
    }
}
