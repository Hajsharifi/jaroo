package ir.jaroo.ui.category

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EmptyFolderCleanerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun deletesOnlyAnEmptyDirectory() {
        val empty = File(tmp.root, "empty").apply { mkdirs() }

        assertTrue(EmptyFolderCleaner.deleteIfEmpty(empty.absolutePath))
        assertFalse(empty.exists())
    }

    @Test
    fun refusesWhenAFileAppeared() {
        val dir = File(tmp.root, "dir").apply { mkdirs() }
        File(dir, "x.txt").writeText("x")

        assertFalse(EmptyFolderCleaner.deleteIfEmpty(dir.absolutePath))
        assertTrue(dir.exists())
    }

    @Test
    fun refusesStandardStorageRoots() {
        val dcim = File(tmp.root, "DCIM").apply { mkdirs() }
        assertFalse(EmptyFolderCleaner.deleteIfEmpty(dcim.absolutePath))
        assertTrue(dcim.exists())
    }

    @Test
    fun allowsAnEmptyChildOfAStandardRoot() {
        val child = File(tmp.root, "DCIM/empty").apply { mkdirs() }
        assertTrue(EmptyFolderCleaner.deleteIfEmpty(child.absolutePath))
    }

    @Test
    fun refusesOtherAppsMediaFolders() {
        val dir = File(tmp.root, "Android/media/com.other/empty").apply { mkdirs() }
        assertFalse(EmptyFolderCleaner.deleteIfEmpty(dir.absolutePath))
        assertTrue(dir.exists())
    }

    @Test
    fun refusesMissingDirectory() {
        assertFalse(EmptyFolderCleaner.deleteIfEmpty(File(tmp.root, "missing").absolutePath))
    }
}
