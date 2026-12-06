package ir.jaroo.util

/**
 * A self-contained HTML storage report the user can save or share.
 *
 * Pure: the caller supplies the numbers, so the markup and the escaping are
 * unit-testable without Android.
 */
object StorageReportHtml {

    data class Row(val label: String, val bytes: Long, val detail: String? = null)

    fun escape(text: String): String = buildString(text.length) {
        text.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    fun build(
        generatedAtMs: Long,
        totalBytes: Long,
        freeBytes: Long,
        categories: List<Row>,
        apps: List<Row>
    ): String {
        val maxCategory = categories.maxOfOrNull { it.bytes }?.coerceAtLeast(1L) ?: 1L
        val maxApp = apps.maxOfOrNull { it.bytes }?.coerceAtLeast(1L) ?: 1L
        return buildString {
            appendLine("<!doctype html>")
            appendLine("<html lang=\"fa\" dir=\"rtl\"><head><meta charset=\"utf-8\">")
            appendLine("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            appendLine("<title>گزارش حافظهٔ جارو</title>")
            appendLine("<style>")
            appendLine("body{font-family:system-ui,Tahoma,sans-serif;background:#f6f7fb;color:#1b1f2a;margin:0;padding:24px}")
            appendLine(".card{background:#fff;border-radius:16px;padding:20px;margin:0 0 16px;box-shadow:0 1px 3px rgba(0,0,0,.08)}")
            appendLine("h1{font-size:20px;margin:0 0 4px}h2{font-size:15px;margin:0 0 12px}")
            appendLine(".muted{color:#5b6472;font-size:12px}")
            appendLine(".bar{height:8px;border-radius:4px;background:#e6e9f2;overflow:hidden;margin-top:6px}")
            appendLine(".bar>i{display:block;height:100%;background:linear-gradient(90deg,#4f46e5,#7c3aed,#14b8a6)}")
            appendLine(".row{display:flex;justify-content:space-between;gap:12px;padding:8px 0;border-bottom:1px solid #eef0f6}")
            appendLine(".row:last-child{border-bottom:0}")
            appendLine("</style></head><body>")
            appendLine("<div class=\"card\"><h1>گزارش حافظهٔ جارو</h1>")
            appendLine("<div class=\"muted\">ساخته‌شده در ${escape(formatDate(generatedAtMs))}</div>")
            appendLine("<div class=\"row\"><span>کل دادهٔ اسکن‌شده</span><b>${escape(formatBytes(totalBytes))}</b></div>")
            appendLine("<div class=\"row\"><span>فضای آزاد</span><b>${escape(formatBytes(freeBytes))}</b></div>")
            appendLine("</div>")

            appendLine("<div class=\"card\"><h2>دسته‌ها</h2>")
            if (categories.isEmpty()) {
                appendLine("<div class=\"muted\">دسته‌ای ثبت نشده است.</div>")
            } else {
                categories.forEach { row ->
                    appendLine("<div class=\"row\"><span>${escape(row.label)}</span><b>${escape(formatBytes(row.bytes))}</b></div>")
                    appendLine("<div class=\"bar\"><i style=\"width:${percent(row.bytes, maxCategory)}%\"></i></div>")
                }
            }
            appendLine("</div>")

            appendLine("<div class=\"card\"><h2>سهم اپ‌ها</h2>")
            if (apps.isEmpty()) {
                appendLine("<div class=\"muted\">داده‌ای برای اپ‌ها ثبت نشده است.</div>")
            } else {
                apps.forEach { row ->
                    appendLine("<div class=\"row\"><span>${escape(row.label)}</span><b>${escape(formatBytes(row.bytes))}</b></div>")
                    appendLine("<div class=\"bar\"><i style=\"width:${percent(row.bytes, maxApp)}%\"></i></div>")
                }
            }
            appendLine("</div>")
            appendLine("</body></html>")
        }
    }

    /** Width of a bar, 1..100 so a non-zero row is always visible. */
    fun percent(value: Long, max: Long): Int {
        if (max <= 0L || value <= 0L) return 0
        return ((value.toDouble() / max.toDouble()) * 100.0).toInt().coerceIn(1, 100)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes بایت"
        val units = listOf("کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
        var value = bytes.toDouble() / 1024.0
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format("%.1f %s", value, units[unit])
    }

    private fun formatDate(epochMs: Long): String {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
        return formatter.format(java.util.Date(epochMs))
    }
}
