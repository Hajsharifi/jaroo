package ir.jaroo.util

/**
 * Gregorian → Jalali conversion, so dates read naturally in a Persian app.
 *
 * The algorithm is the standard one valid for 1900–2100; it is pure so the
 * month labels can be tested without Android.
 */
object JalaliDate {

    private val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    data class Date(val year: Int, val month: Int, val day: Int)

    fun fromEpochMs(epochMs: Long): Date {
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = epochMs
        return fromGregorian(
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH) + 1,
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    fun fromGregorian(gy: Int, gm: Int, gd: Int): Date {
        val daysInMonthBefore = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + daysInMonthBefore[gm - 1]

        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        return if (days < 186) {
            Date(jy, 1 + (days / 31), 1 + (days % 31))
        } else {
            Date(jy, 7 + ((days - 186) / 30), 1 + ((days - 186) % 30))
        }
    }

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    /** e.g. «آذر ۱۴۰۵». */
    fun monthLabel(year: Int, month: Int): String =
        "${monthName(month)} ${year.toString().toPersianDigits()}"
}
