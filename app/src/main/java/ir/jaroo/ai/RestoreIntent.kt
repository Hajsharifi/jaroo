package ir.jaroo.ai

/**
 * Detects an explicit restore request. Like [CleanupIntent], it only produces a
 * confirmation card; the actual move happens after the user taps the button.
 */
object RestoreIntent {

    fun matches(question: String): Boolean {
        val q = question.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("\u200c", "")

        val action = q.contains("برگردان") ||
            q.contains("بازگردانی") ||
            q.contains("restore")
        val target = q.contains("آخرین") ||
            q.contains("سبد") ||
            q.contains("فایل") ||
            q.contains("بازگردانی")

        return action && target
    }
}
