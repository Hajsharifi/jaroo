package ir.jaroo.scan.detect

import ir.jaroo.scan.RawFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ExactDuplicateDetectorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun rawFile(name: String, content: ByteArray): RawFile {
        val f = File(tmp.root, name)
        f.parentFile?.mkdirs()
        f.writeBytes(content)
        return RawFile(
            path = f.absolutePath,
            name = f.name,
            sizeBytes = f.length(),
            lastModifiedEpochMs = f.lastModified()
        )
    }

    @Test
    fun identicalFilesAreGrouped() {
        val content = ByteArray(700 * 1024) { (it % 251).toByte() }
        val a = rawFile("a.jpg", content)
        val b = rawFile("sub/b.jpg", content)

        val groups = ExactDuplicateDetector().find(listOf(a, b), minSizeBytes = 1024)

        assertEquals(1, groups.size)
        assertEquals(2, groups[0].files.size)
        assertEquals(a.sizeBytes, groups[0].wastedBytes)
    }

    @Test
    fun sameSizeDifferentContentNotGrouped() {
        val size = 700 * 1024
        val a = rawFile("a.bin", ByteArray(size) { 1 })
        val b = rawFile("b.bin", ByteArray(size) { 2 })

        val groups = ExactDuplicateDetector().find(listOf(a, b), minSizeBytes = 1024)

        assertTrue(groups.isEmpty())
    }

    @Test
    fun filesBelowMinSizeIgnored() {
        val content = ByteArray(100) { 7 }
        val a = rawFile("small-a.bin", content)
        val b = rawFile("small-b.bin", content)

        val groups = ExactDuplicateDetector().find(listOf(a, b), minSizeBytes = 1024)

        assertTrue(groups.isEmpty())
    }

    @Test
    fun threeCopiesWasteTwoCopies() {
        val content = ByteArray(500 * 1024) { 9 }
        val files = listOf(
            rawFile("1.bin", content),
            rawFile("2.bin", content),
            rawFile("3.bin", content)
        )

        val groups = ExactDuplicateDetector().find(files, minSizeBytes = 1024)

        assertEquals(1, groups.size)
        assertEquals(3, groups[0].files.size)
        assertEquals(2L * 500L * 1024L, groups[0].wastedBytes)
    }

    @Test
    fun uniqueSizesNeverGrouped() {
        val a = rawFile("a.bin", ByteArray(1000) { 1 })
        val b = rawFile("b.bin", ByteArray(2000) { 2 })

        assertTrue(ExactDuplicateDetector().find(listOf(a, b), minSizeBytes = 0).isEmpty())
    }
}