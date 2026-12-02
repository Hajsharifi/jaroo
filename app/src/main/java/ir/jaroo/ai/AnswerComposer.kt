package ir.jaroo.ai

import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

/**
 * Composes grounded Persian answers from a [ScanSummary] without any model.
 * Every number comes from the last scan; nothing is invented.
 */
object AnswerComposer {

    fun compose(question: String, summary: ScanSummary?): String {
        if (summary == null) {
            return "هنوز اسکنی انجام نشده است. اول از داشبورد اسکن را اجرا کن تا بتوانم بر اساس " +
                "فایل‌های واقعی گوشی‌ات جواب بدهم."
        }
        return when (val route = ChatRouter.route(question)) {
            RoutedQuestion.BiggestSpace -> biggest(summary)
            RoutedQuestion.TrashStatus -> trash(summary)
            RoutedQuestion.Report -> report(summary)
            RoutedQuestion.SafeToDelete -> safe(summary)
            is RoutedQuestion.Category -> category(summary, route.tag)
            RoutedQuestion.Fallback -> fallback(summary)
        }
    }

    private fun biggest(summary: ScanSummary): String {
        val top = summary.facts.sortedByDescending { it.bytes }.take(3)
        if (top.isEmpty()) return "در اسکن آخر هیچ دستهٔ پیشنهادی پیدا نشد."

        val lines = top.mapIndexed { i, fact ->
            "${(i + 1).toPersianDigits()}. ${fact.title}: ${fact.count.toPersianDigits()} فایل، " +
                "${fact.bytes.formatBytesPrecise()}"
        }
        return buildString {
            appendLine("بیشترین حجم اشغال‌شده مربوط به این دسته‌هاست:")
            lines.forEach { appendLine(it) }
            append("پیشنهاد: اول دستهٔ اول را باز کن؛ معمولاً بیشترین فضا با کمترین ریسک از همان‌جا آزاد می‌شود.")
        }
    }

    private fun category(summary: ScanSummary, tag: String): String {
        val fact = summary.facts.find { it.tag == tag }
            ?: return "در اسکن آخر چیزی در این دسته پیدا نشد."
        val hint = CategoryCatalogFallback.hint(tag)

        return buildString {
            appendLine("${fact.title}: ${fact.count.toPersianDigits()} فایل با مجموع ${fact.bytes.formatBytesPrecise()}.")
            appendLine(hint)
            if (fact.warning) {
                append("هشدار: این فایل‌ها به اپ‌های دیگر تعلق دارند و حذفشان می‌تواند در آن اپ مشکل ایجاد کند.")
            }
        }
    }

    private fun safe(summary: ScanSummary): String {
        val safe = summary.safeCategories.sortedByDescending { it.bytes }.take(4)
        if (safe.isEmpty()) {
            return "الان دستهٔ کم‌ریسکی برای پیشنهاد وجود ندارد. اگر دستهٔ رسانهٔ اپ‌های دیگر را می‌بینی، " +
                "آن‌ها را با احتیاط بررسی کن."
        }
        val lines = safe.map {
            "• ${it.title} — ${it.count.toPersianDigits()} فایل، ${it.bytes.formatBytesPrecise()}"
        }
        return buildString {
            appendLine("این دسته‌ها معمولاً بدون ریسک قابل بررسی‌اند:")
            lines.forEach { appendLine(it) }
            append("با این حال قبل از حذف، موارد را یک‌بار در صفحهٔ همان دسته ببین. هیچ‌چیز خودکار حذف نمی‌شود.")
        }
    }

    private fun trash(summary: ScanSummary): String {
        return "در سبد بازیافت ${summary.trashBytes.formatBytesPrecise()} فایل منتظر تصمیم توست و " +
            "${summary.freedBytes.formatBytesPrecise()} فضا تا امروز واقعاً آزاد شده است. " +
            "انتقال به سبد فضا آزاد نمی‌کند؛ برای آزادسازی، سبد را خالی کن (با تأیید خودت)."
    }

    private fun report(summary: ScanSummary): String {
        val top = summary.facts.sortedByDescending { it.bytes }.take(3)
        return buildString {
            appendLine("گزارش حافظه بر اساس آخرین اسکن:")
            appendLine(
                "• ${summary.totalFiles.toPersianDigits()} فایل با مجموع " +
                    "${summary.totalBytes.formatBytesPrecise()}"
            )
            appendLine(
                "• در سبد: ${summary.trashBytes.formatBytesPrecise()} · " +
                    "آزادشده تا امروز: ${summary.freedBytes.formatBytesPrecise()}"
            )
            if (top.isNotEmpty()) {
                appendLine("بیشترین حجم:")
                top.forEach {
                    appendLine(
                        "• ${it.title}: ${it.count.toPersianDigits()} فایل، " +
                            "${it.bytes.formatBytesPrecise()}"
                    )
                }
            }
            append(
                "برای تغییرها نسبت به اسکن قبلی، در صفحهٔ «فایل‌ها» حالت «تغییرها» را ببین. " +
                    "روند هفتگی واقعی نیست، چون فقط دو اسکن آخر نگه داشته می‌شود."
            )
        }
    }

    private fun fallback(summary: ScanSummary): String {
        val biggest = summary.biggest
        return buildString {
            appendLine("می‌توانم دربارهٔ نتیجهٔ اسکن کمکت کنم. مثلاً بپرس:")
            appendLine("• چی بیشترین فضا رو گرفته؟")
            appendLine("• عکس‌های تکراری چقدر فضا می‌گیرند؟")
            appendLine("• چه فایل‌هایی رو بدون ریسک می‌تونم بررسی کنم؟")
            if (biggest != null) {
                append("الان بزرگ‌ترین دسته «${biggest.title}» با ${biggest.bytes.formatBytesPrecise()} است.")
            }
        }
    }

    private object CategoryCatalogFallback {
        fun hint(tag: String) = ir.jaroo.scan.CategoryCatalog.info(tag).fallbackHint
    }
}