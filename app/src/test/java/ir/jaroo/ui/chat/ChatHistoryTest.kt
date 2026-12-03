package ir.jaroo.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryTest {

    private fun entry(text: String) = ChatEntry(ChatEntry.Role.USER, text)

    @Test
    fun blankQueryReturnsEverything() {
        val messages = listOf(entry("a"), entry("b"))
        assertEquals(messages, ChatHistory.filter(messages, "  "))
    }

    @Test
    fun filterIsCaseInsensitive() {
        val messages = listOf(entry("Hello"), entry("bye"))
        assertEquals(listOf("Hello"), ChatHistory.filter(messages, "hello").map { it.text })
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertEquals(emptyList<ChatEntry>(), ChatHistory.filter(listOf(entry("a")), "z"))
    }
}
