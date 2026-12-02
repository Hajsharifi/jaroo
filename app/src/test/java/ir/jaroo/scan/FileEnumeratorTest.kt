package ir.jaroo.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class FileEnumeratorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun write(sizeBytes: Int, relative: String): File {
        val f = File(tmp.root, relative)
        f.parentFile?.mkdirs()
        f.writeBytes(ByteArray(sizeBytes))
        return f
    }

    private fun config(
        excluded: Set<String> = emptySet(),
        includeHidden: Boolean = false,
        minSize: Long = 0
    ) = ScanConfig(
        rootPath = tmp.root.absolutePath,
        excludedPaths = excluded,
        includeHidden = includeHidden,
        minFileSizeBytes = minSize
    )

    @Test
    fun yieldsRegularFiles() {
        write(1000, "DCIM/camera/a.jpg")
        write(2000, "Download/b.zip")

        val files = FileEnumerator(config()).enumerate().toList()

        assertEquals(2, files.size)
        assertTrue(files.any { it.name == "a.jpg" })
        assertTrue(files.any { it.name == "b.zip" })
    }

    @Test
    fun skipsAndroidDataAndObb() {
        write(1000, "normal/file.jpg")
        write(1000, "Android/data/com.other/files/cache.bin")
        write(1000, "Android/obb/com.other/main.obb")

        val names = FileEnumerator(config()).enumerate().map { it.name }.toList()

        assertEquals(listOf("file.jpg"), names)
    }

    @Test
    fun skipsOwnMediaDirectory() {
        write(1000, "Android/media/ir.jaroo/trash/deleted.jpg")
        write(1000, "Android/media/com.whatsapp/WhatsApp/Media/photo.jpg")

        val names = FileEnumerator(config()).enumerate().map { it.name }.toList()

        assertEquals(listOf("photo.jpg"), names)
    }

    @Test
    fun respectsExcludedPaths() {
        write(1000, "keep/a.jpg")
        write(1000, "skipme/b.jpg")

        val excluded = setOf("${tmp.root.absolutePath}/skipme")
        val names = FileEnumerator(config(excluded = excluded)).enumerate().map { it.name }.toList()

        assertEquals(listOf("a.jpg"), names)
    }

    @Test
    fun hiddenDirectoriesSkippedUnlessRequested() {
        write(1000, ".hidden/secret.jpg")
        write(1000, "visible/v.jpg")

        val withoutHidden = FileEnumerator(config()).enumerate().map { it.name }.toList()
        val withHidden = FileEnumerator(config(includeHidden = true)).enumerate().map { it.name }.toList()

        assertEquals(listOf("v.jpg"), withoutHidden)
        assertTrue(withHidden.containsAll(listOf("secret.jpg", "v.jpg")))
    }

    @Test
    fun respectsMinSize() {
        write(100, "small.jpg")
        write(5000, "big.jpg")

        val names = FileEnumerator(config(minSize = 1024)).enumerate().map { it.name }.toList()

        assertEquals(listOf("big.jpg"), names)
    }

    @Test
    fun missingRootYieldsNothing() {
        val cfg = ScanConfig(rootPath = "${tmp.root.absolutePath}/does-not-exist")
        assertTrue(FileEnumerator(cfg).enumerate().toList().isEmpty())
    }

    @Test
    fun scanTreeCollectsFilesAndEmptyDirectoriesInOnePass() {
        write(1000, "DCIM/a.jpg")
        File(tmp.root, "empty/nested").mkdirs()

        val tree = FileEnumerator(config()).scanTree()

        assertEquals(1, tree.files.size)
        assertEquals(listOf("empty"), tree.emptyDirectories.map { it.name })
    }

    @Test
    fun symlinkLoopTerminates() {
        write(1000, "DCIM/a.jpg")
        val link = File(tmp.root, "loop")
        val created = runCatching {
            Files.createSymbolicLink(link.toPath(), tmp.root.toPath())
        }.isSuccess
        assumeTrue("filesystem does not support symlinks", created)

        val files = FileEnumerator(config()).enumerate().toList()

        assertEquals(1, files.size)
    }

    @Test
    fun reportsOnlyTheTopmostEmptyDirectory() {
        File(tmp.root, "a/b/c").mkdirs()

        val names = FileEnumerator(config()).emptyDirectories().map { it.name }

        assertEquals(listOf("a"), names)
    }

    @Test
    fun hiddenContentMakesADirectoryNonEmpty() {
        File(tmp.root, "keep").mkdirs()
        File(tmp.root, "keep/.nomedia").writeBytes(ByteArray(1))

        assertTrue(FileEnumerator(config()).emptyDirectories().isEmpty())
    }

    @Test
    fun protectedDirectoriesAreNeverReported() {
        File(tmp.root, "Android/data/com.x/cache").mkdirs()

        assertTrue(FileEnumerator(config()).emptyDirectories().isEmpty())
    }

    @Test
    fun reportsAnEmptyChildOfANonEmptyParent() {
        write(1000, "parent/file.jpg")
        File(tmp.root, "parent/empty").mkdirs()

        val names = FileEnumerator(config()).emptyDirectories().map { it.name }

        assertEquals(listOf("empty"), names)
    }

}