package ir.jaroo.widget

import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTextTest {

    @Test
    fun freeSpaceUsesPersianDigits() {
        val text = WidgetText.freeSpace(1024L * 1024 * 1024)
        assertTrue(text.contains("فضای آزاد"))
        assertTrue(text.contains("۱.۰ گیگابایت"))
    }

    @Test
    fun totalIsPrefixedWithFrom() {
        assertTrue(WidgetText.total(2L * 1024 * 1024 * 1024).startsWith("از "))
    }

    @Test
    fun lastScanShowsCountAndSize() {
        val text = WidgetText.lastScan(
            LastScanSnapshot(filesSeen = 1200, bytesScanned = 2L * 1024 * 1024 * 1024, completedAt = 1)
        )
        assertTrue(text.contains("آخرین اسکن"))
        assertTrue(text.contains("۱۲۰۰"))
        assertTrue(text.contains("۲.۰ گیگابایت"))
    }

    @Test
    fun missingLastScanSaysSo() {
        assertTrue(WidgetText.lastScan(null).contains("هنوز اسکنی"))
    }
}
