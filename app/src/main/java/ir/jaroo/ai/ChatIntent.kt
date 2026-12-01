package ir.jaroo.ai

/** How the assistant treats the next question. */
enum class ChatMode {
    /** Decide per question: storage questions get scan data, everything else is chat. */
    AUTO,

    /** Always plain conversation, even if the question mentions files. */
    CHAT,

    /** Always ground the answer in the last scan. */
    STORAGE
}

/**
 * Decides whether a question is about the phone's storage.
 *
 * Before this existed every prompt carried the full scan summary and the
 * storage tools, so the model answered "how much space do I have?" even when
 * asked for a joke. A question is a storage question only when it talks about
 * files, space, cleanup or the scan; everything else is ordinary chat.
 */
object ChatIntent {

    private val storageWords = listOf(
        "فایل", "فضا", "حافظه", "حجم", "مموری", "storage", "memory",
        "اسکن", "scan", "پاکسازی", "پاک سازی", "پاک‌سازی", "تمیز کردن", "پاک کن",
        "حذف", "delete", "تکراری", "duplicate", "سبد", "بازیافت", "trash",
        "دانلود", "download", "اسکرین", "screenshot", "ویدیو", "فیلم", "video",
        "عکس", "تصویر", "photo", "image", "گیگ", "gig", "مگابایت", "mb", "gb",
        "apk", "واتساپ", "whatsapp", "تلگرام", "telegram", "ذخیره‌سازی",
        "بزرگترین", "بزرگ‌ترین", "بدون ریسک", "بدون خطر", "چی فضا"
    )

    // Normalised once so "پاک‌سازی" in a question still matches "پاکسازی".
    private val normalizedWords: List<String> by lazy { storageWords.map(::normalize) }

    fun isStorageQuestion(question: String): Boolean {
        val q = normalize(question)
        if (q.isEmpty()) return false
        return normalizedWords.any { q.contains(it) }
    }

    fun resolve(mode: ChatMode, question: String): Boolean = when (mode) {
        ChatMode.STORAGE -> true
        ChatMode.CHAT -> false
        ChatMode.AUTO -> isStorageQuestion(question)
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("\u200c", "")
            .trim()
}
