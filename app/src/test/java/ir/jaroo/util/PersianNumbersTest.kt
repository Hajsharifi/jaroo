package ir.jaroo.util

import org.junit.Test
import org.junit.Assert.*

class PersianNumbersTest {

    @Test
    fun toPersianDigits_convertsAndKeepsSeparators() {
        assertEquals("۱۴۰۳/۰۹/۰۸", "1403/09/08".toPersianDigits())
    }

    @Test
    fun toPersianDigits_handlesMixedContent() {
        assertEquals("حجم: ۱۲۳ مگابایت", "حجم: 123 مگابایت".toPersianDigits())
    }

    @Test
    fun toPersianDigits_emptyString() {
        assertEquals("", "".toPersianDigits())
    }

    @Test
    fun toPersianDigits_noDigits() {
        assertEquals("متن فارسی", "متن فارسی".toPersianDigits())
    }

    @Test
    fun formatBytes_formatsCorrectly() {
        assertEquals("۵۰۰ بایت".toPersianDigits(), 500L.formatBytes())
        assertEquals("۱ کیلوبایت".toPersianDigits(), 1024L.formatBytes())
        assertEquals("۱ مگابایت".toPersianDigits(), (1024L * 1024).formatBytes())
        assertEquals("۱ گیگابایت".toPersianDigits(), (1024L * 1024 * 1024).formatBytes())
        assertEquals("۱ ترابایت".toPersianDigits(), (1024L * 1024 * 1024 * 1024).formatBytes())
    }

    @Test
    fun formatBytesPrecise_formatsWithDecimal() {
        assertEquals("۱.۵ کیلوبایت".toPersianDigits(), (1536L).formatBytesPrecise()) // 1.5 KB
        assertEquals("۲.۵ مگابایت".toPersianDigits(), (2621440L).formatBytesPrecise()) // 2.5 MB
    }
}