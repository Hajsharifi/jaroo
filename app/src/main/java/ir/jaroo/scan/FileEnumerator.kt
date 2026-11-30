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

        while (pending.isNotEmpty()) {
            val dir = pending.removeFirst()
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
}