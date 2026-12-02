package ir.jaroo.ai

import ir.jaroo.scan.FileKinds
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

data class FileExplainInput(
    val name: String,
    val kind: String?,
    val sizeBytes: Long,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val lastModifiedEpochMs: Long? = null,
    val nowEpochMs: Long = System.currentTimeMillis()
)

/**
 * Builds a factual explanation from metadata only.
 *
 * The assistant does not read the file's content here: this is a deterministic
 * summary of what the scan already knows. It never recommends automatic
 * deletion and never invents what is inside a document or archive.
 */
object FileExplainer {

    fun explain(input: FileExplainInput): String {
        val kind = input.kind ?: FileKinds.of(input.name, null).name
        val lines = mutableListOf<String>()

        lines += "این یک ${kindLabel(kind)} است با حجم ${input.sizeBytes.formatBytesPrecise()}."

        if (input.sizeBytes >= 100L * 1024 * 1024) {
            lines += "حجمش از ۱۰۰ مگابایت بیشتر است؛ در فهرست فایل‌های بزرگ هم دیده می‌شود."
        } else if (input.sizeBytes < 1024L * 1024) {
            lines += "حجمش کمتر از یک مگابایت است."
        }

        if (input.width != null && input.height != null) {
            val shape = when {
                input.width > input.height * 1.2 -> "افقی"
                input.height > input.width * 1.2 -> "عمودی"
                else -> "مربع"
            }
            val dimensions = "${input.width.toPersianDigits()}×${input.height.toPersianDigits()}"
            lines += "ابعادش $dimensions است ($shape)."
        }

        input.durationMs?.let { duration ->
            val totalSeconds = duration / 1000
            val minutes = totalSeconds / 60
            val seconds = (totalSeconds % 60).toString().padStart(2, '0')
            lines += "مدتش حدود ${minutes.toPersianDigits()}:${seconds.toPersianDigits()} است."
        }

        input.lastModifiedEpochMs?.let { modified ->
            val days = ((input.nowEpochMs - modified) / DAY_MS).coerceAtLeast(0)
            lines += when {
                days >= 365 -> "بیش از یک سال است که تغییر نکرده."
                days >= 60 -> "حدود ${(days / 30).toPersianDigits()} ماه است که تغییر نکرده."
                days >= 2 -> "${days.toPersianDigits()} روز است که تغییر نکرده."
                else -> "اخیراً تغییر کرده است."
            }
        }

        when (kind) {
            "PHOTO" -> lines +=
                "برای عکس، نسخه‌ای که ابعاد بزرگ‌تری دارد معمولاً بهترین نسخه است."
            "VIDEO" -> lines +=
                "ویدیوها بیشترین حجم را اشغال می‌کنند؛ اگر نسخهٔ اصلی جای دیگری داری، این یکی اضافه است."
            "AUDIO" -> lines +=
                "فایل صوتی است؛ برای جست‌وجوی معنایی هم می‌توانی ایندکسش کنی."
            "DOCUMENT" -> lines +=
                "سند است؛ پیش‌نمایش PDF یا متن را ببین تا بدانی به آن نیاز داری یا نه."
            "ARCHIVE" -> lines +=
                "آرشیو است؛ در پیش‌نمایش فهرست محتوایش را ببین. اگر نسخهٔ بازشده را داری، خود آرشیو اضافه است."
            "APK" -> lines +=
                "بستهٔ نصب برنامه است. اگر برنامه روی گوشی نصب است، نگه‌داشتن فایل نصب معمولاً لازم نیست."
            else -> lines +=
                "نوع دقیقش شناخته نشده؛ قبل از هر تصمیمی خودش را باز کن."
        }

        lines += "این توضیح از مشخصات خود فایل ساخته شده، نه از محتوای آن. حذف فقط با تصمیم تو انجام می‌شود."
        return lines.joinToString("\n")
    }

    private fun kindLabel(kind: String): String = when (kind) {
        "PHOTO" -> "عکس"
        "VIDEO" -> "ویدیو"
        "AUDIO" -> "فایل صوتی"
        "DOCUMENT" -> "سند"
        "ARCHIVE" -> "آرشیو"
        "APK" -> "بستهٔ نصب اندروید"
        else -> "فایل"
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000
}
