package ir.jaroo.photo

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoSourceTest {

    @Test
    fun screenshotPathWins() {
        assertEquals(
            PhotoSource.SCREENSHOT,
            PhotoSourceClassifier.classify("/storage/emulated/0/DCIM/Screenshots/a.png", "a.png", null)
        )
    }

    @Test
    fun screenshotNameWins() {
        assertEquals(
            PhotoSource.SCREENSHOT,
            PhotoSourceClassifier.classify("/storage/emulated/0/Pictures/a.png", "Screenshot_2024.png", null)
        )
    }

    @Test
    fun cameraMakeMeansCamera() {
        assertEquals(
            PhotoSource.CAMERA,
            PhotoSourceClassifier.classify("/storage/emulated/0/DCIM/a.jpg", "a.jpg", "Xiaomi")
        )
    }

    @Test
    fun downloadFolderIsDownload() {
        assertEquals(
            PhotoSource.DOWNLOAD,
            PhotoSourceClassifier.classify("/storage/emulated/0/Download/a.jpg", "a.jpg", null)
        )
    }

    @Test
    fun unknownIsOther() {
        assertEquals(
            PhotoSource.OTHER,
            PhotoSourceClassifier.classify("/storage/emulated/0/Pictures/a.jpg", "a.jpg", null)
        )
    }
}
