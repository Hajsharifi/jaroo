package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipFile

class FileActionsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun zipWritesEveryMember() {
        val a = File(tmp.root, "a.txt").apply { writeText("alpha") }
        val b = File(tmp.root, "b.txt").apply { writeText("beta") }
        val out = File(tmp.root, "out.zip")

        assertTrue(FileActions.zip(listOf(a, b), out))

        ZipFile(out).use { zip ->
            val names = zip.entries().toList().map { it.name }.sorted()
            assertEquals(listOf("a.txt", "b.txt"), names)
            assertEquals("alpha", zip.getInputStream(zip.getEntry("a.txt")).reader().readText())
        }
    }

    @Test
    fun duplicateNamesAreNotDropped() {
        val dir1 = File(tmp.root, "one").apply { mkdirs() }
        val dir2 = File(tmp.root, "two").apply { mkdirs() }
        val a = File(dir1, "same.txt").apply { writeText("1") }
        val b = File(dir2, "same.txt").apply { writeText("2") }
        val out = File(tmp.root, "out.zip")

        assertTrue(FileActions.zip(listOf(a, b), out))

        ZipFile(out).use { zip ->
            assertEquals(2, zip.entries().toList().size)
        }
    }

    @Test
    fun zipFailsForMissingMemberAndLeavesNoPartialFile() {
        val out = File(tmp.root, "out.zip")
        assertFalse(FileActions.zip(listOf(File(tmp.root, "missing.txt")), out))
        assertFalse(out.exists())
    }

    @Test
    fun zipNameUsesFirstFileAndCount() {
        val name = FileActions.zipName(
            listOf(File("/x/photo.jpg"), File("/x/other.jpg")),
            nowMs = 1234
        )
        assertEquals("photo-2-1234.zip", name)
    }
}
