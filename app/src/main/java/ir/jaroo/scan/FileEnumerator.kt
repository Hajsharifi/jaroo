package ir.jaroo.scan

import java.io.File

/**
 * Configuration for a storage scan.
 *
 * [rootPath] is the shared-storage root (on device: /storage/emulated/0).
 * It is passed in explicitly so the enumerator stays pure JVM code and can be
 * exercised against temporary directories in tests.
 */
data class ScanConfig(
    val rootPath: String,
    val excludedPaths: Set<String> = emptySet(),
    val includeHidden: Boolean = false,
    val minFileSizeBytes: Long = 256L * 1024,
    val ownPackageName: String = "ir.jaroo"
) {
    /** True when [path] is a directory that must never be scanned. */
    fun isProtectedDirectory(path: String): Boolean {
        val normalized = path.trimEnd('/')
        val androidData = "$rootPath/Android/data"
        val androidObb = "$rootPath/Android/obb"
        val ownMedia = "$rootPath/Android/media/$ownPackageName"

        if (normalized == androidData || normalized.startsWith("$androidData/")) return true
        if (normalized == androidObb || normalized.startsWith("$androidObb/")) return true
        if (normalized == ownMedia || normalized.startsWith("$ownMedia/")) return true

        return excludedPaths.any { excluded ->
            val e = excluded.trimEnd('/')
            e.isNotEmpty() && (normalized == e || normalized.startsWith("$e/"))
        }
    }
}

/** A file discovered by the enumerator, before metadata enrichment. */
data class RawFile(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long
)

/** Files and empty directories collected in one tree walk. */
data class ScanTree(
    val files: List<RawFile>,
    val emptyDirectories: List<File>
)

/**
 * Walks [ScanConfig.rootPath] and yields candidate files.
 *
 * Guarantees:
 * - Protected directories (Android/data, Android/obb, our own media dir, user
 *   exclusions) are pruned and never entered.
 * - Hidden directories are skipped unless [ScanConfig.includeHidden] is set.
 * - Unreadable directories are skipped instead of crashing.
 * - Files smaller than [ScanConfig.minFileSizeBytes] are not yielded.
 */
class FileEnumerator(private val config: ScanConfig) {

    fun enumerate(): Sequence<RawFile> = sequence {
        val root = File(config.rootPath)
        if (!root.isDirectory) return@sequence

        val pending = ArrayDeque<File>()
        pending.add(root)
        val visited = mutableSetOf<String>()

        while (pending.isNotEmpty()) {
            val dir = pending.removeFirst()
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(key)) continue // symlink loop or duplicate path
            val children = dir.listFiles() ?: continue // unreadable → skip

            for (child in children) {
                if (child.isDirectory) {
                    if (!shouldSkipDirectory(child)) pending.add(child)
                    continue
                }
                if (!child.isFile) continue
                if (passesFilters(child)) {
                    yield(
                        RawFile(
                            path = child.absolutePath,
                            name = child.name,
                            sizeBytes = child.length(),
                            lastModifiedEpochMs = child.lastModified()
                        )
                    )
                }
            }
        }
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        if (config.isProtectedDirectory(dir.absolutePath)) return true
        if (!config.includeHidden && dir.isHidden) return true
        return !dir.canRead()
    }

    private fun passesFilters(file: File): Boolean {
        if (file.length() < config.minFileSizeBytes) return false
        if (!config.includeHidden && file.isHidden) return false
        return file.canRead()
    }

    /**
     * One walk that collects both the files to scan and the empty directories.
     *
     * The old scanner walked the tree three times (count, scan, empty folders).
     * This version walks once; [onCount] reports the running file count so the
     * counting phase still has progress. Any file counts as content for the
     * empty-folder rule, even if it is below the scan size filter.
     */
    fun scanTree(onCount: (Int) -> Unit = {}): ScanTree {
        val root = File(config.rootPath)
        if (!root.isDirectory) return ScanTree(emptyList(), emptyList())

        val files = mutableListOf<RawFile>()
        val emptyCandidates = mutableListOf<File>()
        val visited = mutableSetOf<String>()

        fun walk(dir: File): Boolean {
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(key)) return true
            val children = dir.listFiles() ?: return true

            var hasContent = false
            for (child in children) {
                if (child.isDirectory) {
                    val skipped = config.isProtectedDirectory(child.absolutePath) ||
                        (!config.includeHidden && child.isHidden)
                    if (skipped) {
                        hasContent = true
                    } else if (walk(child)) {
                        hasContent = true
                    }
                } else {
                    hasContent = true
                    if (passesFilters(child)) {
                        files += RawFile(
                            path = child.absolutePath,
                            name = child.name,
                            sizeBytes = child.length(),
                            lastModifiedEpochMs = child.lastModified()
                        )
                        onCount(files.size)
                    }
                }
            }

            if (!hasContent && dir.absolutePath != root.absolutePath) {
                emptyCandidates += dir
            }
            return hasContent
        }

        walk(root)

        val candidatePaths = emptyCandidates.mapTo(mutableSetOf()) { it.absolutePath }
        val empty = emptyCandidates.filter { dir ->
            val parent = dir.parentFile ?: return@filter true
            parent.absolutePath !in candidatePaths
        }
        return ScanTree(files = files, emptyDirectories = empty)
    }

    /**
     * Directories that contain no file at all, hidden files included.
     *
     * Only the topmost empty directory of a branch is returned: if `a/b` is
     * empty, `a` is empty too, and deleting `a` removes `b` with it. Protected,
     * hidden, and unreadable directories count as content, so the scanner never
     * offers to delete something it refused to inspect.
     */
    fun emptyDirectories(): List<File> {
        val root = File(config.rootPath)
        if (!root.isDirectory) return emptyList()

        val candidates = mutableListOf<File>()
        val visited = mutableSetOf<String>()

        fun walk(dir: File): Boolean {
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(key)) return true
            val children = dir.listFiles() ?: return true

            var hasContent = false
            for (child in children) {
                if (child.isDirectory) {
                    val skipped = config.isProtectedDirectory(child.absolutePath) ||
                        (!config.includeHidden && child.isHidden)
                    if (skipped) {
                        hasContent = true
                    } else if (walk(child)) {
                        hasContent = true
                    }
                } else {
                    hasContent = true
                }
            }

            if (!hasContent && dir.absolutePath != root.absolutePath) candidates += dir
            return hasContent
        }

        walk(root)

        val candidatePaths = candidates.mapTo(mutableSetOf()) { it.absolutePath }
        return candidates.filter { dir ->
            val parent = dir.parentFile ?: return@filter true
            parent.absolutePath !in candidatePaths
        }
    }
}