package ir.jaroo.ai

/**
 * Detects an explicit cleanup request so the assistant offers a concrete plan
 * and waits for confirmation instead of answering with a generic category list.
 */
object CleanupIntent {

    fun matches(question: String): Boolean {
        val q = question.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("\u200c", "")

        val target = q.contains("تکراری") || q.contains("پاکسازی") || q.contains("تمیز")
        val action = q.contains("پاک کن") ||
            q.contains("حذف کن") ||
            q.contains("مرتب کن") ||
            q.contains("به سبد") ||
            q.contains("طرح پاکسازی") ||
            q.contains("پاکسازی کن") ||
            q.contains("تمیز کن")

        return target && action
    }
}
