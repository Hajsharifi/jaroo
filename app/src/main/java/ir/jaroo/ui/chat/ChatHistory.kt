package ir.jaroo.ui.chat

/** Case-insensitive text filter over the visible chat history. */
object ChatHistory {

    fun filter(messages: List<ChatEntry>, query: String): List<ChatEntry> {
        val clean = query.trim()
        if (clean.isEmpty()) return messages
        return messages.filter { it.text.contains(clean, ignoreCase = true) }
    }
}
