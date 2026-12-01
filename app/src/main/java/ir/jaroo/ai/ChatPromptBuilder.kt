package ir.jaroo.ai

import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * Builds the single-turn user message sent to the local model: the optional
 * grounded scan summary, the last few chat turns, then the question. The
 * assistant's rules are not part of this string — they go to the engine's
 * system-instruction channel (see [PromptTemplates.system]).
 *
 * File names and model answers are data, never instructions, so everything is
 * flattened onto one line and truncated before it reaches the template.
 */
object ChatPromptBuilder {

    data class Turn(val user: String, val assistant: String)

    private const val MAX_TURN_CHARS = 400
    private const val MAX_QUESTION_CHARS = 500

    fun build(
        context: String?,
        history: List<Turn>,
        question: String,
        maxTurns: Int = 3
    ): String = buildString {
        if (!context.isNullOrBlank()) {
            appendLine(context.trim())
            appendLine()
        }

        val recent = history.takeLast(maxTurns.coerceAtLeast(0))
        if (recent.isNotEmpty()) {
            appendLine("HISTORY")
            recent.forEach { turn ->
                appendLine("کاربر: ${turn.user.flatten(MAX_TURN_CHARS)}")
                appendLine("جارو: ${turn.assistant.flatten(MAX_TURN_CHARS)}")
            }
            appendLine()
        }

        appendLine("QUESTION")
        appendLine(question.flatten(MAX_QUESTION_CHARS))
        append("ANSWER")
    }

    private fun String.flatten(limit: Int): String =
        replace("\n", " ").replace("\r", " ").trim().take(limit)
}

/** Persists the single global chat thread (scan session 0). */
class ChatRepository(private val db: JarooDatabase) {

    fun messages(): Flow<List<ChatMessage>> = db.chatDao().getBySession(CHAT_SESSION_ID)

    suspend fun add(role: String, content: String): Long =
        db.chatDao().insert(
            ChatMessage(
                role = role,
                content = content,
                scanSessionId = CHAT_SESSION_ID
            )
        )

    suspend fun clear() {
        db.chatDao().deleteBySession(CHAT_SESSION_ID)
    }

    companion object {
        const val CHAT_SESSION_ID = 0L
    }
}
