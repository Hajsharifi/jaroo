package ir.jaroo.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupIntentTest {

    @Test
    fun recognisesAnActionableDuplicateRequest() {
        assertTrue(CleanupIntent.matches("نسخه‌های تکراری را مرتب کن"))
        assertTrue(CleanupIntent.matches("تکراری‌ها را حذف کن"))
        assertTrue(CleanupIntent.matches("یه طرح پاک‌سازی بده"))
    }

    @Test
    fun doesNotTreatAQuestionAsAnAction() {
        assertFalse(CleanupIntent.matches("عکس‌های تکراری چقدر فضا می‌گیرند؟"))
        assertFalse(CleanupIntent.matches("چی بیشترین فضا رو گرفته؟"))
        assertFalse(CleanupIntent.matches("تکراری‌ها را نشان بده"))
    }
}
