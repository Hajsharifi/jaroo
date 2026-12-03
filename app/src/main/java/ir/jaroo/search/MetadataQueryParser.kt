package ir.jaroo.search

import ir.jaroo.scan.FileKind

enum class MetadataSort {
    SIZE_DESC,
    SIZE_ASC,
    DATE_DESC,
    DATE_ASC,
    NAME
}

/** Structured filters parsed from a Persian natural-language query. */
data class MetadataQuery(
    val kinds: Set<FileKind> = emptySet(),
    val minBytes: Long? = null,
    val maxBytes: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    val folderContains: String? = null,
    val blurry: Boolean = false,
    val duplicate: Boolean = false,
    val screenshot: Boolean = false,
    val sort: MetadataSort? = null,
    val text: String? = null
) {
    val isEmpty: Boolean
        get() = kinds.isEmpty() && minBytes == null && maxBytes == null &&
            modifiedAfter == null && modifiedBefore == null && folderContains == null &&
            !blurry && !duplicate && !screenshot && sort == null && text.isNullOrBlank()
}

/**
 * Rule-based Persian query parser. It is deterministic and offline on purpose:
 * a small model would be slower and less predictable for filters like
 * "عکس‌های بزرگ‌تر از ۵ مگابایت از پارسال".
 */
object MetadataQueryParser {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    private val moreSize = Regex(
        "(?:بزرگ‌تر|بزرگتر|بیشتر|بالاتر|حداقل|بالای|بیش)\\s*از?\\s*" +
            "(\\d+(?:\\.\\d+)?)\\s*(بایت|کیلوبایت|مگابایت|گیگابایت|ترابایت|kb|mb|gb|tb)",
        RegexOption.IGNORE_CASE
    )
    private val lessSize = Regex(
        "(?:کوچک‌تر|کوچکتر|کمتر|پایین‌تر|پایینتر|حداکثر|زیر)\\s*از?\\s*" +
            "(\\d+(?:\\.\\d+)?)\\s*(بایت|کیلوبایت|مگابایت|گیگابایت|ترابایت|kb|mb|gb|tb)",
        RegexOption.IGNORE_CASE
    )
    private val olderThan = Regex(
        "(?:قدیمی‌تر|قدیمیتر)\\s*از\\s*(\\d+)\\s*روز",
        RegexOption.IGNORE_CASE
    )
    private val newerThan = Regex(
        "(?:جدیدتر|تازه‌تر|تازهتر)\\s*از\\s*(\\d+)\\s*روز",
        RegexOption.IGNORE_CASE
    )
    private val folder = Regex(
        "(?:در\\s+)?پوشه(?:ٔ|\\s+)\\s*([^\\s]+)",
        RegexOption.IGNORE_CASE
    )

    fun parse(raw: String, nowMs: Long = System.currentTimeMillis()): MetadataQuery {
        var query = normalizeDigits(raw)
        var minBytes: Long? = null
        var maxBytes: Long? = null
        var modifiedAfter: Long? = null
        var modifiedBefore: Long? = null
        var folderContains: String? = null
        var blurry = false
        var duplicate = false
        var screenshot = false
        var sort: MetadataSort? = null
        val kinds = mutableSetOf<FileKind>()

        moreSize.find(query)?.let { match ->
            minBytes = toBytes(match.groupValues[1], match.groupValues[2])
            query = query.replace(match.value, " ")
        }
        lessSize.find(query)?.let { match ->
            maxBytes = toBytes(match.groupValues[1], match.groupValues[2])
            query = query.replace(match.value, " ")
        }
        olderThan.find(query)?.let { match ->
            val days = match.groupValues[1].toLongOrNull() ?: 0L
            modifiedBefore = nowMs - days * DAY_MS
            query = query.replace(match.value, " ")
        }
        newerThan.find(query)?.let { match ->
            val days = match.groupValues[1].toLongOrNull() ?: 0L
            modifiedAfter = nowMs - days * DAY_MS
            query = query.replace(match.value, " ")
        }
        folder.find(query)?.let { match ->
            folderContains = match.groupValues[1].trim().takeIf { it.isNotBlank() }
            query = query.replace(match.value, " ")
        }

        val lower = query.lowercase()
        if (lower.contains("پارسال") || lower.contains("سال گذشته")) {
            modifiedAfter = nowMs - 365 * DAY_MS
            query = query.replace("پارسال", " ").replace("سال گذشته", " ")
        }
        if (lower.contains("امسال")) {
            modifiedAfter = nowMs - 365 * DAY_MS
            query = query.replace("امسال", " ")
        }
        if (lower.contains("ماه گذشته") || lower.contains("ماه قبل")) {
            modifiedAfter = nowMs - 30 * DAY_MS
            query = query.replace("ماه گذشته", " ").replace("ماه قبل", " ")
        }
        if (lower.contains("هفته گذشته") || lower.contains("هفته قبل")) {
            modifiedAfter = nowMs - 7 * DAY_MS
            query = query.replace("هفته گذشته", " ").replace("هفته قبل", " ")
        }
        if (lower.contains("دیروز")) {
            modifiedAfter = nowMs - DAY_MS
            query = query.replace("دیروز", " ")
        }
        if (lower.contains("امروز")) {
            modifiedAfter = nowMs
            query = query.replace("امروز", " ")
        }

        if (lower.contains("تار") || lower.contains("blurry")) {
            blurry = true
            query = query.replace("تار", " ").replace("blurry", " ")
        }
        if (lower.contains("تکراری") || lower.contains("duplicate")) {
            duplicate = true
            query = query.replace("تکراری", " ").replace("duplicate", " ")
        }
        if (lower.contains("اسکرین‌شات") || lower.contains("اسکرین شات") ||
            lower.contains("screenshot")
        ) {
            screenshot = true
            query = query.replace("اسکرین‌شات", " ")
                .replace("اسکرین شات", " ")
                .replace("screenshot", " ")
        }

        fun kind(keywords: List<String>, kind: FileKind) {
            if (keywords.any { lower.contains(it) }) {
                kinds += kind
                keywords.forEach { query = query.replace(it, " ", ignoreCase = true) }
            }
        }
        kind(listOf("عکس", "تصویر", "photo", "image"), FileKind.PHOTO)
        kind(listOf("ویدیو", "فیلم", "video"), FileKind.VIDEO)
        kind(listOf("صدا", "آهنگ", "موسیقی", "audio", "music"), FileKind.AUDIO)
        kind(listOf("سند", "مدرک", "document", "pdf"), FileKind.DOCUMENT)
        kind(listOf("آرشیو", "archive", "zip"), FileKind.ARCHIVE)
        kind(listOf("apk", "برنامه"), FileKind.APK)

        if (lower.contains("بزرگ‌ترین") || lower.contains("بزرگترین")) {
            sort = MetadataSort.SIZE_DESC
            query = query.replace("بزرگ‌ترین", " ").replace("بزرگترین", " ")
        } else if (lower.contains("کوچک‌ترین") || lower.contains("کوچکترین")) {
            sort = MetadataSort.SIZE_ASC
            query = query.replace("کوچک‌ترین", " ").replace("کوچکترین", " ")
        } else if (lower.contains("جدیدترین")) {
            sort = MetadataSort.DATE_DESC
            query = query.replace("جدیدترین", " ")
        } else if (lower.contains("قدیمی‌ترین") || lower.contains("قدیمیترین")) {
            sort = MetadataSort.DATE_ASC
            query = query.replace("قدیمی‌ترین", " ").replace("قدیمیترین", " ")
        }

        // Drop filler only as whole tokens: "را" is a word, but it is also
        // inside "قرارداد", and a substring replace would corrupt the name.
        val filler = setOf(
            "های", "ها", "از", "در", "با", "را", "که", "و", "این", "آن",
            "همه", "همهٔ", "کل", "تمام", "فایل", "فایل‌های", "فایلهای"
        )
        val text = query.split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in filler }
            .joinToString(" ")
            .trim()
            .takeIf { it.length >= 2 }

        return MetadataQuery(
            kinds = kinds,
            minBytes = minBytes,
            maxBytes = maxBytes,
            modifiedAfter = modifiedAfter,
            modifiedBefore = modifiedBefore,
            folderContains = folderContains,
            blurry = blurry,
            duplicate = duplicate,
            screenshot = screenshot,
            sort = sort,
            text = text
        )
    }

    private fun normalizeDigits(value: String): String {
        val persian = "۰۱۲۳۴۵۶۷۸۹"
        val arabic = "٠١٢٣٤٥٦٧٨٩"
        val out = StringBuilder(value.length)
        for (ch in value) {
            val p = persian.indexOf(ch)
            val a = arabic.indexOf(ch)
            when {
                p >= 0 -> out.append(p)
                a >= 0 -> out.append(a)
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun toBytes(number: String, unit: String): Long? {
        val value = number.toDoubleOrNull() ?: return null
        val multiplier = when (unit.lowercase()) {
            "بایت" -> 1L
            "کیلوبایت", "kb" -> 1024L
            "مگابایت", "mb" -> 1024L * 1024
            "گیگابایت", "gb" -> 1024L * 1024 * 1024
            "ترابایت", "tb" -> 1024L * 1024 * 1024 * 1024
            else -> 1L
        }
        return (value * multiplier).toLong()
    }
}
