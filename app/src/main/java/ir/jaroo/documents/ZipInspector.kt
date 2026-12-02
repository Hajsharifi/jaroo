package ir.jaroo.documents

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
    val names: List<String>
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
}
