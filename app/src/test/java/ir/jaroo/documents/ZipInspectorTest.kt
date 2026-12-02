package ir.jaroo.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipInspectorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun zip(vararg entries: Pair<String, String>): File {
        val file = File(tmp.root, "test.zip")
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("folder/"))
            out.closeEntry()
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    @Test
    fun listsOnlyFiles() {
        val entries = ZipInspector.entries(zip("a.txt" to "same", "b.txt" to "other").absolutePath)

        assertEquals(2, entries.size)
        assertTrue(entries.none { it.name.endsWith("/") })
    }

    @Test
    fun findsEntriesWithTheSameSizeAndCrc() {
        val entries = ZipInspector.entries(
            zip("a.txt" to "same", "b.txt" to "same", "c.txt" to "other").absolutePath
        )

        val duplicates = ZipInspector.duplicates(entries)

        assertEquals(1, duplicates.size)
        assertEquals(setOf("a.txt", "b.txt"), duplicates.single().names.toSet())
    }

    @Test
    fun verificationKeepsRealDuplicates() {
        val path = zip("a.txt" to "same", "b.txt" to "same").absolutePath
        val groups = ZipInspector.verifiedDuplicates(path, ZipInspector.entries(path))

        assertEquals(1, groups.size)
        assertTrue(groups.single().verified)
    }

    @Test
    fun verificationDropsAFalseCrcGroup() {
        val path = zip("a.txt" to "aaaa", "b.txt" to "bbbb").absolutePath
        val fake = listOf(
            ZipEntryInfo("a.txt", 4, 4, 1),
            ZipEntryInfo("b.txt", 4, 4, 1)
        )

        assertTrue(ZipInspector.verifiedDuplicates(path, fake).isEmpty())
    }

    @Test
    fun missingArchiveIsEmptyNotACrash() {
        assertTrue(ZipInspector.entries(File(tmp.root, "nope.zip").absolutePath).isEmpty())
    }
}
