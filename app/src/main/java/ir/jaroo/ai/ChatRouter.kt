package ir.jaroo.ai

/** Deterministic intent routing for chat questions. */
sealed interface RoutedQuestion {
    data object BiggestSpace : RoutedQuestion
    data class Category(val tag: String) : RoutedQuestion
    data object SafeToDelete : RoutedQuestion
    data object TrashStatus : RoutedQuestion
    data object Report : RoutedQuestion
    data object Fallback : RoutedQuestion
}

object ChatRouter {

    private val categoryKeywords: List<Pair<String, List<String>>> = listOf(
        "DUPLICATE_EXACT" to listOf("تکراری"),
        "DUPLICATE_NEAR" to listOf("تقریباً تکراری", "شبیه"),
        "BLURRY" to listOf("تار", "بلور"),
        "OLD_SCREENSHOT" to listOf("اسکرین", "screenshot"),
        "LARGE_VIDEO" to listOf("ویدیو", "فیلم"),
        "LARGE_FILE" to listOf("فایل بزرگ", "فایل‌های بزرگ", "حجم زیاد"),
        "OLD_DOWNLOAD" to listOf("دانلود"),
        "OLD_ARCHIVE" to listOf("آرشیو", "zip قدیمی", "rar", "7z"),
        "INSTALLED_APK" to listOf("apk", "بسته"),
        "OTHER_APP_MEDIA" to listOf("واتساپ", "تلگرام", "اپ دیگر", "اپ‌های", "اپها", "اپ های"),
        "EMPTY_FOLDER" to listOf("پوشهٔ خالی", "پوشه خالی")
    )

    fun route(question: String): RoutedQuestion {
        val q = question.lowercase().trim()
        if (q.isEmpty()) return RoutedQuestion.Fallback

        if (q.contains("سبد") || q.contains("trash")) return RoutedQuestion.TrashStatus

        if (q.contains("گزارش") || q.contains("هفتگی") || q.contains("روند")) {
            return RoutedQuestion.Report
        }

        if (q.contains("بدون ریسک") || q.contains("بدون خطر") || q.contains("مطمئن") ||
            q.contains("امن") || q.contains("چه چیزی رو می‌تونم") || q.contains("چه چیزی را می‌توانم")
        ) {
            return RoutedQuestion.SafeToDelete
        }

        if (q.contains("بیشترین فضا") || q.contains("چی فضا") || q.contains("چی بیشترین") ||
            q.contains("حجم") || q.contains("فضا رو گرفته") || q.contains("فضا را گرفته")
        ) {
            // A category mention wins over the generic "space" question.
            for ((tag, words) in categoryKeywords) {
                if (words.any { KeywordMatcher.contains(question, it) }) {
                    return RoutedQuestion.Category(tag)
                }
            }
            return RoutedQuestion.BiggestSpace
        }

        for ((tag, words) in categoryKeywords) {
            if (words.any { KeywordMatcher.contains(question, it) }) {
                return RoutedQuestion.Category(tag)
            }
        }

        return RoutedQuestion.Fallback
    }
}