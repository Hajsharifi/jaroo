package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Parsing and summing the media other apps keep under Android/media. */
class OtherAppMediaTest {

    @Test
    fun packageNameIsReadFromTheAndroidMediaSegment() {
        assertEquals(
            "com.whatsapp",
            OtherAppMedia.packageNameOf("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/a.jpg")
        )
    }

    @Test
    fun aPathOutsideAndroidMediaHasNoPackage() {
        assertNull(OtherAppMedia.packageNameOf("/storage/emulated/0/DCIM/Camera/x.jpg"))
    }

    @Test
    fun theAndroidMediaFolderItselfHasNoPackage() {
        assertNull(OtherAppMedia.packageNameOf("/storage/emulated/0/Android/media"))
    }

    @Test
    fun anEmptyPackageSegmentHasNoPackage() {
        assertNull(OtherAppMedia.packageNameOf("/storage/emulated/0/Android/media//file.jpg"))
    }

    @Test
    fun aMediaSegmentInTheMiddleOfThePathIsUsed() {
        assertEquals(
            "com.telegram",
            OtherAppMedia.packageNameOf("/storage/emulated/0/Android/media/com.telegram/Telegram/Tiles/file.mp4")
        )
    }

    @Test
    fun sizesOfTheSamePackageAreSummed() {
        val files = listOf(
            OtherAppMedia.FileSize("/storage/emulated/0/Android/media/com.x/a.jpg", 100),
            OtherAppMedia.FileSize("/storage/emulated/0/Android/media/com.x/b.jpg", 250),
            OtherAppMedia.FileSize("/storage/emulated/0/Android/media/com.y/c.jpg", 70)
        )

        val totals = OtherAppMedia.aggregateByPackage(files)

        assertEquals(350L, totals["com.x"])
        assertEquals(70L, totals["com.y"])
    }

    @Test
    fun filesOutsideAndroidMediaAreIgnored() {
        val files = listOf(
            OtherAppMedia.FileSize("/storage/emulated/0/DCIM/a.jpg", 100),
            OtherAppMedia.FileSize("/storage/emulated/0/Android/media/com.x/a.jpg", 10)
        )

        val totals = OtherAppMedia.aggregateByPackage(files)

        assertEquals(mapOf("com.x" to 10L), totals)
    }

    @Test
    fun anEmptyFileListProducesNoTotals() {
        assertEquals(emptyMap<String, Long>(), OtherAppMedia.aggregateByPackage(emptyList()))
    }
}
