package ir.jaroo.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipExtractorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun zip(vararg entries: Pair<String, String>): File {
        val file = File(tmp.root, "test.zip")
        ZipOutputStream(file.outputStream()).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    @Test
    fun extractsNormalEntries() {
        val archive = zip("a.txt" to "alpha", "dir/b.txt" to "beta")
        val destination = File(tmp.root, "out")

        val result = ZipExtractor.extract(archive, destination)

        assertEquals(2, result.extracted)
        assertEquals("alpha", File(destination, "a.txt").readText())
        assertEquals("beta", File(destination, "dir/b.txt").readText())
    }

    @Test
    fun zipSlipEntryIsSkipped() {
        val archive = zip("../evil.txt" to "bad", "safe.txt" to "ok")
        val destination = File(tmp.root, "out")

        val result = ZipExtractor.extract(archive, destination)

        assertEquals(1, result.extracted)
        assertEquals(1, result.skipped)
        assertFalse(File(tmp.root, "evil.txt").exists())
        assertTrue(File(destination, "safe.txt").exists())
    }

    @Test
    fun missingArchiveFails() {
        val result = ZipExtractor.extract(File(tmp.root, "nope.zip"), File(tmp.root, "out"))
        assertEquals(1, result.failed)
    }
}
