package ir.jaroo.scan.hash

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class FileHasherTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun fullHashStopsAsSoonAsItIsCancelled() {
        val file = File(tmp.root, "big.bin").apply { writeBytes(ByteArray(1024 * 1024)) }
        var checks = 0

        val error = runCatching {
            FileHasher.fullHash(file) { checks++ >= 1 }
        }.exceptionOrNull()

        assertEquals(HashCancelledException::class.java, error?.javaClass)
    }

    @Test
    fun partialHashStopsAsSoonAsItIsCancelled() {
        val file = File(tmp.root, "big.bin").apply { writeBytes(ByteArray(256 * 1024)) }

        val error = runCatching {
            FileHasher.partialHash(file) { true }
        }.exceptionOrNull()

        assertEquals(HashCancelledException::class.java, error?.javaClass)
    }

    @Test
    fun fullHashStillMatchesSha256() {
        val contents = "jaroo".toByteArray()
        val file = File(tmp.root, "small.bin").apply { writeBytes(contents) }
        val expected = MessageDigest.getInstance("SHA-256")
            .digest(contents)
            .joinToString("") { "%02x".format(it) }

        assertEquals(expected, FileHasher.fullHash(file))
    }
}
