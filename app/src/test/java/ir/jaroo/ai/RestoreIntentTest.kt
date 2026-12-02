package ir.jaroo.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreIntentTest {

    @Test
    fun recognisesAnExplicitRestore() {
        assertTrue(RestoreIntent.matches("آخرین فایل را از سبد برگردان"))
        assertTrue(RestoreIntent.matches("بازگردانی کن"))
        assertTrue(RestoreIntent.matches("آخرین مورد را برگردان"))
    }

    @Test
    fun doesNotTreatAQuestionAsAnAction() {
        assertFalse(RestoreIntent.matches("سبد چطور است؟"))
        assertFalse(RestoreIntent.matches("چی بیشترین فضا رو گرفته؟"))
    }
}
