package ir.jaroo.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatIntentTest {

    @Test
    fun storageQuestionsAreRecognised() {
        val questions = listOf(
            "چی بیشترین فضا رو گرفته؟",
            "بزرگ‌ترین فایل‌های گوشی چیا هستن؟",
            "چقدر با عکس‌های تکراری فضا گرفته شده؟",
            "یه طرح پاک‌سازی بده",
            "توی سبد بازیافت چی دارم؟",
            "چند گیگ خالی دارم؟"
        )

        questions.forEach { question ->
            assertTrue(question, ChatIntent.isStorageQuestion(question))
        }
    }

    @Test
    fun ordinaryConversationIsNotHijacked() {
        val questions = listOf(
            "یه جوک بگو",
            "سلام، حالت چطوره؟",
            "یه ایمیل کاری کوتاه برام بنویس",
            "پایتخت استرالیا کجاست؟",
            "این جمله رو به انگلیسی ترجمه کن: من گرسنه‌ام",
            "۲۳ ضربدر ۱۷ چند می‌شه؟",
            "یه اسم برای گربه پیشنهاد بده"
        )

        questions.forEach { question ->
            assertFalse(question, ChatIntent.isStorageQuestion(question))
        }
    }

    @Test
    fun shortTokensDoNotMatchInsideUnrelatedWords() {
        assertFalse(ChatIntent.isStorageQuestion("a number"))
        assertFalse(ChatIntent.isStorageQuestion("ستاره‌ها"))
    }

    @Test
    fun anEmptyQuestionIsNotAStorageQuestion() {
        assertFalse(ChatIntent.isStorageQuestion("   "))
    }

    @Test
    fun theModeCanForceEitherBehaviour() {
        assertTrue(ChatIntent.resolve(ChatMode.STORAGE, "یه جوک بگو"))
        assertFalse(ChatIntent.resolve(ChatMode.CHAT, "چقدر فضا دارم؟"))
        assertTrue(ChatIntent.resolve(ChatMode.AUTO, "چقدر فضا دارم؟"))
    }

    @Test
    fun arabicLettersAndZwnjAreNormalised() {
        assertTrue(ChatIntent.isStorageQuestion("پاک‌سازی کن"))
        assertTrue(ChatIntent.isStorageQuestion("فايل‌هاي بزرگ"))
    }
}
