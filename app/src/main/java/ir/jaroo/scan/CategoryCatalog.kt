package ir.jaroo.scan

import ir.jaroo.scan.detect.FileCategory

/** Persian titles and deterministic fallback explanations for each category. */
object CategoryCatalog {

    data class Info(
        val title: String,
        val fallbackHint: String,
        val warning: Boolean = false,
        val priority: Int = 0
    )

    private val byName: Map<String, Info> = mapOf(
        FileCategory.DUPLICATE_EXACT.name to Info(
            "فایل‌های تکراری",
            "این فایل‌ها بایت‌به‌بایت یکسان‌اند؛ با نگه‌داشتن یک نسخه، فضای باقی نسخه‌ها آزاد می‌شود.",
            priority = 100
        ),
        FileCategory.DUPLICATE_NEAR.name to Info(
            "عکس‌های تقریباً تکراری",
            "این عکس‌ها با تغییر جزئی گرفته شده‌اند؛ معمولاً می‌توان همه را جز بهترین نسخه حذف کرد.",
            priority = 90
        ),
        FileCategory.BLURRY.name to Info(
            "عکس‌های تار",
            "تیزی این عکس‌ها پایین است و معمولاً ارزش نگه‌داشتن ندارند؛ قبل از حذف یک‌بار نگاه کن.",
            priority = 60
        ),
        FileCategory.OLD_SCREENSHOT.name to Info(
            "اسکرین‌شات‌های قدیمی",
            "اسکرین‌شات‌هایی که مدت‌هاست باز نشده‌اند؛ بخش زیادی از آن‌ها دیگر لازم نیستند.",
            priority = 50
        ),
        FileCategory.LARGE_FILE.name to Info(
            "فایل‌های بزرگ",
            "این فایل‌ها بزرگ‌ترین سهم را در اشغال فضا دارند؛ بررسی‌شان بیشترین بازده را دارد.",
            priority = 80
        ),
        FileCategory.LARGE_VIDEO.name to Info(
            "ویدیوهای بزرگ",
            "ویدیوها بیشترین حجم را اشغال می‌کنند؛ اگر نسخهٔ اصلی جای دیگری داری، حذفشان فضای زیادی آزاد می‌کند.",
            priority = 85
        ),
        FileCategory.OLD_VIDEO.name to Info(
            "ویدیوهای قدیمی",
            "ویدیوهایی که بیش از یک سال دست نخورده‌اند؛ معمولاً دیگر لازم نیستند.",
            priority = 70
        ),
        FileCategory.LARGE_AUDIO.name to Info(
            "فایل‌های صوتی بزرگ",
            "پادکست‌ها و ضبط‌های صوتی حجیم که اغلب یک‌بار شنیده شده‌اند.",
            priority = 55
        ),
        FileCategory.OLD_DOWNLOAD.name to Info(
            "دانلودهای قدیمی",
            "فایل‌های پوشهٔ دانلود که مدت‌هاست دست نخورده‌اند؛ اغلب یک‌بار مصرف بوده‌اند.",
            priority = 40
        ),
        FileCategory.OLD_ARCHIVE.name to Info(
            "آرشیوهای قدیمی",
            "فایل‌های zip، rar و 7z که مدت زیادی دست نخورده‌اند؛ اگر محتوایش را " +
                "لازم نداری، فضای خوبی آزاد می‌شود.",
            priority = 35
        ),
        FileCategory.INSTALLED_APK.name to Info(
            "APK نصب‌شده",
            "این بسته‌ها قبلاً نصب شده‌اند؛ نگه‌داشتن فایل APK معمولاً لازم نیست.",
            priority = 30
        ),
        FileCategory.OTHER_APP_MEDIA.name to Info(
            "رسانهٔ اپ‌های دیگر (واتساپ/تلگرام)",
            "این فایل‌ها به اپ‌های دیگر تعلق دارند؛ حذفشان می‌تواند در آن اپ مشکل ایجاد کند. با احتیاط انتخاب کن.",
            warning = true,
            priority = 20
        ),
        FileCategory.EMPTY_FOLDER.name to Info(
            "پوشه‌های خالی",
            "پوشه‌هایی که هیچ فایلی ندارند و فقط شلوغی می‌سازند.",
            priority = 10
        )
    )

    val orderedNames: List<String> = listOf(
        FileCategory.DUPLICATE_EXACT.name,
        FileCategory.LARGE_VIDEO.name,
        FileCategory.LARGE_FILE.name,
        FileCategory.OLD_VIDEO.name,
        FileCategory.DUPLICATE_NEAR.name,
        FileCategory.BLURRY.name,
        FileCategory.LARGE_AUDIO.name,
        FileCategory.OLD_SCREENSHOT.name,
        FileCategory.OLD_DOWNLOAD.name,
        FileCategory.OLD_ARCHIVE.name,
        FileCategory.INSTALLED_APK.name,
        FileCategory.OTHER_APP_MEDIA.name,
        FileCategory.EMPTY_FOLDER.name
    )

    fun info(name: String): Info =
        byName[name] ?: Info(name, "پیشنهاد حذف برای این دسته در دسترس نیست.")

    fun title(name: String): String = info(name).title
}