package ir.jaroo.documents

import java.security.MessageDigest
import java.util.zip.ZipFile

/** One file inside a zip archive, without decompressing it. */
data class ZipEntryInfo(
    val name: String,
    val size: Long,
    val compressedSize: Long,
    val crc: Long
)

/** Entries inside one archive that share the same size and CRC32. */
data class ZipDuplicateGroup(
    val size: Long,
    val crc: Long,
    val names: List<String>,
    /** True when the group was confirmed by SHA-256, not only CRC+size. */
    val verified: Boolean = false
)

/**
 * Read-only zip inspection.
 *
 * Duplicate detection inside one archive uses the CRC32 and uncompressed size
 * that the zip already stores, so no entry is decompressed. This is a
 * within-archive view, not a cross-archive content hash.
 */
object ZipInspector {

    fun entries(path: String, maxEntries: Int = 2000): List<ZipEntryInfo> = runCatching {
        ZipFile(path).use { zip ->
            zip.entries().asSequence()
                .filter { !it.isDirectory }
                .take(maxEntries)
                .map { entry ->
                    ZipEntryInfo(
                        name = entry.name,
                        size = entry.size,
                        compressedSize = entry.compressedSize,
                        crc = entry.crc
                    )
                }
                .toList()
        }
    }.getOrDefault(emptyList())

    fun duplicates(entries: List<ZipEntryInfo>): List<ZipDuplicateGroup> =
        entries
            .filter { it.size > 0 && it.crc >= 0 }
            .groupBy { it.size to it.crc }
            .values
            .filter { it.size >= 2 }
            .map { group ->
                ZipDuplicateGroup(
                    size = group.first().size,
                    crc = group.first().crc,
                    names = group.map { it.name }
                )
            }
            .sortedByDescending { it.size * it.names.size }

    /**
     * Confirms CRC groups by hashing the actual entry bytes. Entries larger
     * than [MAX_VERIFY_BYTES] keep the CRC result (marked unverified) instead of
     * reading gigabytes just to draw a list.
     */
    fun verifiedDuplicates(path: String, entries: List<ZipEntryInfo>): List<ZipDuplicateGroup> {
        val groups = duplicates(entries)
        if (groups.isEmpty()) return emptyList()

        return runCatching {
            ZipFile(path).use { zip ->
                groups.flatMap { group ->
                    val hashed = group.names.mapNotNull { name ->
                        val entry = zip.getEntry(name) ?: return@mapNotNull null
                        if (entry.size > MAX_VERIFY_BYTES) return@mapNotNull name to null
                        val digest = MessageDigest.getInstance("SHA-256")
                        zip.getInputStream(entry).use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                digest.update(buffer, 0, read)
                            }
                        }
                        name to digest.digest().joinToString("") {
                            "%02x".format(it.toInt() and 0xFF)
                        }
                    }

                    if (hashed.any { it.second == null }) {
                        return@flatMap listOf(group)
                    }

                    hashed.groupBy { it.second }
                        .values
                        .filter { it.size >= 2 }
                        .map { same ->
                            group.copy(
                                names = same.map { it.first },
                                verified = true
                            )
                        }
                }
            }
        }.getOrDefault(groups)
    }

    private const val MAX_VERIFY_BYTES = 64L * 1024 * 1024
}
