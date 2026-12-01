package ir.jaroo.scan.hash

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Streaming hashing helpers used by the duplicate detector. */
object FileHasher {

    const val DEFAULT_PARTIAL_BYTES = 64 * 1024

    /**
     * Hash of the first [bytes] bytes of [file]. Cheap first pass used to split
     * same-size candidates before computing a full hash.
     */
    fun partialHash(
        file: File,
        bytes: Long = DEFAULT_PARTIAL_BYTES.toLong(),
        isCancelled: () -> Boolean = { false }
    ): String = file.inputStream().use { it.digestFirst(bytes, isCancelled) }

    /** Full SHA-256 of the file contents. */
    fun fullHash(
        file: File,
        isCancelled: () -> Boolean = { false }
    ): String = file.inputStream().use { it.digestAll(isCancelled) }

    private fun InputStream.digestFirst(limit: Long, isCancelled: () -> Boolean): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var remaining = limit
        while (remaining > 0) {
            if (isCancelled()) throw HashCancelledException()
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = read(buffer, 0, toRead)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            remaining -= read
        }
        return digest.digest().toHex()
    }

    private fun InputStream.digestAll(isCancelled: () -> Boolean): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            if (isCancelled()) throw HashCancelledException()
            val read = read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String {
        val out = StringBuilder(size * 2)
        for (b in this) out.append(((b.toInt() and 0xFF) + 0x100).toString(16).substring(1))
        return out.toString()
    }
}
