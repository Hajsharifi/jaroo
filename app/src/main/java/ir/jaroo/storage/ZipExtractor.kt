package ir.jaroo.storage

import java.io.File
import java.util.zip.ZipInputStream

data class ZipExtractResult(
    val extracted: Int,
    val skipped: Int,
    val failed: Int,
    val bytes: Long
)

/**
 * Extracts a zip without ever writing outside [destination]. Entries that try
 * to escape (zip-slip), directories, and archives over the size/entry caps are
 * skipped rather than trusted.
 */
object ZipExtractor {

    private const val BUFFER = 8192
    private const val DEFAULT_MAX_BYTES = 2L * 1024 * 1024 * 1024
    private const val DEFAULT_MAX_ENTRIES = 10_000

    fun extract(
        zip: File,
        destination: File,
        maxBytes: Long = DEFAULT_MAX_BYTES,
        maxEntries: Int = DEFAULT_MAX_ENTRIES
    ): ZipExtractResult {
        if (!zip.isFile) return ZipExtractResult(0, 0, 1, 0)
        destination.mkdirs()
        val root = destination.canonicalFile
        val rootPrefix = root.path + File.separator

        var extracted = 0
        var skipped = 0
        var failed = 0
        var bytes = 0L
        var entries = 0

        try {
            ZipInputStream(zip.inputStream().buffered()).use { input ->
                var entry = input.nextEntry
                while (entry != null) {
                    entries++
                    if (entries > maxEntries) {
                        skipped++
                        break
                    }
                    val target = File(root, entry.name).canonicalFile
                    if (!target.path.startsWith(rootPrefix)) {
                        skipped++
                        entry = input.nextEntry
                        continue
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                        entry = input.nextEntry
                        continue
                    }

                    target.parentFile?.mkdirs()
                    val output = target.outputStream().buffered()
                    try {
                        val buffer = ByteArray(BUFFER)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            bytes += read
                            if (bytes > maxBytes) {
                                output.close()
                                target.delete()
                                return ZipExtractResult(extracted, skipped + 1, failed, bytes)
                            }
                            output.write(buffer, 0, read)
                        }
                    } finally {
                        runCatching { output.close() }
                    }
                    extracted++
                    entry = input.nextEntry
                }
            }
        } catch (t: Throwable) {
            failed++
        }
        return ZipExtractResult(extracted, skipped, failed, bytes)
    }
}
