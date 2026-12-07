package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppMediaBreakdownTest {

    private fun file(path: String, size: Long) = OtherAppMedia.FileSize(path, size)

    @Test
    fun theTypeComesFromTheExtension() {
        assertEquals(MediaType.IMAGE, AppMediaBreakdown.typeOf("/a/b.jpg"))
        assertEquals(MediaType.VIDEO, AppMediaBreakdown.typeOf("/a/b.MP4"))
        assertEquals(MediaType.AUDIO, AppMediaBreakdown.typeOf("/a/b.opus"))
        assertEquals(MediaType.DOCUMENT, AppMediaBreakdown.typeOf("/a/b.pdf"))
        assertEquals(MediaType.OTHER, AppMediaBreakdown.typeOf("/a/b.xyz"))
    }

    @Test
    fun aFileWithoutAnExtensionIsOther() {
        assertEquals(MediaType.OTHER, AppMediaBreakdown.typeOf("/a/b"))
    }

    @Test
    fun mediaIsSplitPerPackageAndType() {
        val breakdown = AppMediaBreakdown.byPackage(
            listOf(
                file("/storage/emulated/0/Android/media/com.whatsapp/Media/a.jpg", 100),
                file("/storage/emulated/0/Android/media/com.whatsapp/Media/b.mp4", 900),
                file("/storage/emulated/0/Android/media/org.telegram.messenger/T/c.jpg", 50)
            )
        )

        assertEquals(100L, breakdown["com.whatsapp"]?.get(MediaType.IMAGE))
        assertEquals(900L, breakdown["com.whatsapp"]?.get(MediaType.VIDEO))
        assertEquals(50L, breakdown["org.telegram.messenger"]?.get(MediaType.IMAGE))
    }

    @Test
    fun filesOutsideAndroidMediaAreIgnored() {
        val breakdown = AppMediaBreakdown.byPackage(
            listOf(file("/storage/emulated/0/DCIM/a.jpg", 100))
        )

        assertEquals(emptyMap<String, Map<MediaType, Long>>(), breakdown)
    }

    @Test
    fun theTotalOfOnePackageAddsEveryType() {
        val perType = mapOf(MediaType.IMAGE to 100L, MediaType.VIDEO to 900L)

        assertEquals(1000L, AppMediaBreakdown.totalOf(perType))
    }

    @Test
    fun theTypeLabelsArePersian() {
        assertEquals("عکس", AppMediaBreakdown.label(MediaType.IMAGE))
        assertEquals("ویدیو", AppMediaBreakdown.label(MediaType.VIDEO))
    }
}
