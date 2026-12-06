package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageReportHtmlTest {

    private val report = StorageReportHtml.build(
        generatedAtMs = 1_800_000_000_000L,
        totalBytes = 5L * 1024 * 1024 * 1024,
        freeBytes = 20L * 1024 * 1024 * 1024,
        categories = listOf(
            StorageReportHtml.Row("تکراری", 2L * 1024 * 1024 * 1024),
            StorageReportHtml.Row("بزرگ", 1L * 1024 * 1024 * 1024)
        ),
        apps = listOf(
            StorageReportHtml.Row("دوربین", 3L * 1024 * 1024 * 1024),
            StorageReportHtml.Row("تلگرام", 1L * 1024 * 1024 * 1024)
        )
    )

    @Test
    fun theReportIsAWholeHtmlDocument() {
        assertTrue(report.startsWith("<!doctype html>"))
        assertTrue(report.contains("</html>"))
        assertTrue(report.contains("dir=\"rtl\""))
    }

    @Test
    fun theReportNamesBothSections() {
        assertTrue(report.contains("دسته‌ها"))
        assertTrue(report.contains("سهم اپ‌ها"))
    }

    @Test
    fun theReportShowsTheTotals() {
        assertTrue(report.contains("5.0 گیگابایت"))
        assertTrue(report.contains("20.0 گیگابایت"))
    }

    @Test
    fun theBiggestRowGetsAFullBar() {
        assertTrue(report.contains("width:100%"))
    }

    @Test
    fun htmlInALabelIsEscaped() {
        val escaped = StorageReportHtml.escape("<script>alert(\"x\")</script>")

        assertEquals("&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt;", escaped)
    }

    @Test
    fun aLabelWithMarkupCannotBreakTheReport() {
        val hostile = StorageReportHtml.build(
            generatedAtMs = 0L,
            totalBytes = 1,
            freeBytes = 1,
            categories = listOf(StorageReportHtml.Row("<b>x</b>", 1)),
            apps = emptyList()
        )

        assertTrue(hostile.contains("&lt;b&gt;x&lt;/b&gt;"))
        assertTrue(!hostile.contains("<b>x</b>"))
    }

    @Test
    fun anEmptyReportStillRenders() {
        val empty = StorageReportHtml.build(0L, 0, 0, emptyList(), emptyList())

        assertTrue(empty.contains("دسته‌ای ثبت نشده است."))
        assertTrue(empty.contains("داده‌ای برای اپ‌ها ثبت نشده است."))
    }

    @Test
    fun aTinyNonZeroRowIsStillVisible() {
        assertEquals(1, StorageReportHtml.percent(1, 1_000_000))
    }

    @Test
    fun aZeroRowHasNoBar() {
        assertEquals(0, StorageReportHtml.percent(0, 100))
    }
}
