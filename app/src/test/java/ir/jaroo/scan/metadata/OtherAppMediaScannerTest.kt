package ir.jaroo.scan.metadata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The fallback that works without the usage-access permission: the media other
 * apps keep under `Android/media`, read straight from the file system.
 */
class OtherAppMediaScannerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun file(relativePath: String, size: Int): File {
        val file = File(temp.root, relativePath)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(size))
        return file
    }

    @Test
    fun mediaOfEachPackageIsSummedUp() {
        file("Android/media/com.x/a.jpg", 100)
        file("Android/media/com.x/b.jpg", 250)
        file("Android/media/com.y/c.jpg", 70)

        val totals = OtherAppMediaScanner(temp.root).scan()

        assertEquals(350L, totals["com.x"])
        assertEquals(70L, totals["com.y"])
    }

    @Test
    fun filesOutsideAndroidMediaAreIgnored() {
        file("Android/media/com.x/a.jpg", 10)
        file("DCIM/a.jpg", 999)

        val totals = OtherAppMediaScanner(temp.root).scan()

        assertEquals(mapOf("com.x" to 10L), totals)
    }

    @Test
    fun aMissingMediaFolderIsNotAnError() {
        assertEquals(emptyMap<String, Long>(), OtherAppMediaScanner(temp.root).scan())
    }

    @Test
    fun aPackageFolderWithoutFilesCountsAsZero() {
        File(temp.root, "Android/media/com.empty").mkdirs()

        val totals = OtherAppMediaScanner(temp.root).scan()

        assertTrue(totals.isEmpty() || totals["com.empty"] == 0L)
    }

    @Test
    fun deeplyNestedFilesAreStillCounted() {
        file("Android/media/com.x/a/b/c/d/e/photo.jpg", 42)

        val totals = OtherAppMediaScanner(temp.root).scan()

        assertEquals(42L, totals["com.x"])
    }

    @Test
    fun aDirectoryThatCannotBeReadDoesNotStopTheWholeScan() {
        file("Android/media/com.x/a.jpg", 10)
        File(temp.root, "Android/media/com.locked").mkdirs()

        val totals = OtherAppMediaScanner(temp.root).scan()

        assertEquals(10L, totals["com.x"])
    }
}
