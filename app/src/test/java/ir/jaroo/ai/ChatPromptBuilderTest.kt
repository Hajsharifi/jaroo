package ir.jaroo.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPromptBuilderTest {

    private val history = (1..8).flatMap { turn ->
        listOf(
            ChatPromptBuilder.Turn(user = "پرسش $turn", assistant = "پاسخ $turn")
        )
    }

    @Test
    fun includesContextAndQuestion() {
        val prompt = ChatPromptBuilder.build(
            context = "SUMMARY\n۱۰ فایل تکراری",
            history = emptyList(),
            question = "چی تکراری دارم؟"
        )

        assertTrue(prompt.contains("۱۰ فایل تکراری"))
        assertTrue(prompt.contains("چی تکراری دارم؟"))
        assertTrue(prompt.endsWith("ANSWER"))
    }

    @Test
    fun aPlainChatQuestionCarriesNoScanData() {
        val prompt = ChatPromptBuilder.build(
            context = null,
            history = emptyList(),
            question = "یه جوک بگو"
        )

        assertFalse(prompt.contains("SUMMARY"))
        assertFalse(prompt.contains("CATEGORIES"))
        assertTrue(prompt.contains("یه جوک بگو"))
    }

    @Test
    fun keepsOnlyTheMostRecentTurns() {
        val prompt = ChatPromptBuilder.build(
            context = null,
            history = history,
            question = "q",
            maxTurns = 3
        )

        assertTrue(prompt.contains("پرسش 8"))
        assertTrue(prompt.contains("پرسش 6"))
        assertFalse(prompt.contains("پرسش 5"))
        assertFalse(prompt.contains("پرسش 1"))
    }

    @Test
    fun flattensNewlinesInTheQuestionToKeepTheTemplateIntact() {
        val prompt = ChatPromptBuilder.build(
            context = null,
            history = emptyList(),
            question = "خط اول\nخط دوم"
        )

        assertTrue(prompt.contains("خط اول خط دوم"))
    }

    @Test
    fun truncatesVeryLongTurns() {
        val prompt = ChatPromptBuilder.build(
            context = null,
            history = listOf(ChatPromptBuilder.Turn("x".repeat(5000), "y".repeat(5000))),
            question = "q"
        )

        assertTrue(prompt.length < 2500)
    }
}
