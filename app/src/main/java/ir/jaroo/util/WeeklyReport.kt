package ir.jaroo.util

/**
 * The one-paragraph weekly summary. Pure, so the wording is testable and the
 * worker only supplies numbers.
 */
object WeeklyReport {

    fun summary(
        freedBytes: Long,
        trashBytes: Long,
        reclaimableBytes: Long,
        scanAgeDays: Int
    ): String = buildString {
        if (freedBytes > 0) {
            append("این هفته ${freedBytes.formatBytesPrecise()} آزاد کردی. ")
        } else {
            append("این هفته چیزی آزاد نشد. ")
        }
        if (trashBytes > 0) {
            append("سبد ${trashBytes.formatBytesPrecise()} دارد؛ اگر لازمشان نداری خالی‌اش کن. ")
        }
        if (reclaimableBytes > 0) {
            append("${reclaimableBytes.formatBytesPrecise()} دیگر هم قابل آزادسازی است. ")
        }
        if (scanAgeDays >= 7) {
            append("آخرین اسکن ${scanAgeDays.toString().toPersianDigits()} روز پیش بود؛ یک اسکن تازه بزن.")
        }
    }.trim()

    /** True when the summary says something worth a notification. */
    fun worthNotifying(freedBytes: Long, trashBytes: Long, reclaimableBytes: Long): Boolean =
        freedBytes > 0 || trashBytes > 0 || reclaimableBytes > 0
}
