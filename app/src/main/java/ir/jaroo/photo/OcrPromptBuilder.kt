package ir.jaroo.photo

enum class OcrLanguage {
    AUTO,
    PERSIAN,
    ENGLISH
}

/** Bilingual OCR prompts; the old prompt asked for Persian only. */
object OcrPromptBuilder {

    fun prompt(language: OcrLanguage): String = buildString {
        append("هر متن فارسی یا انگلیسی را عیناً و بدون ترجمه، خط‌به‌خط بنویس. ")
        when (language) {
            OcrLanguage.AUTO -> append("زبان را خودت تشخیص بده. ")
            OcrLanguage.PERSIAN -> append("متن فارسی را دقیق بنویس. ")
            OcrLanguage.ENGLISH -> append("متن انگلیسی را دقیق و بدون ترجمه بنویس. ")
        }
        append("اگر جدول است، ستون‌ها را با | جدا کن. ")
        append("کلمهٔ ناخوانا را [نامشخص] بگذار. هیچ توضیح یا ترجمه‌ای اضافه نکن.")
    }

    fun systemPrompt(): String =
        "تو یک OCR دقیق هستی. فقط متن دیده‌شده را برگردان."
}
