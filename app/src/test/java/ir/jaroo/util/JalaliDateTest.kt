package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class JalaliDateTest {

    @Test
    fun nowruzTwoThousandTwentyFourIsTheFirstOfFarvardin() {
        val date = JalaliDate.fromGregorian(2024, 3, 20)

        assertEquals(1403, date.year)
        assertEquals(1, date.month)
        assertEquals(1, date.day)
    }

    @Test
    fun aDecemberDateFallsInAzar() {
        val date = JalaliDate.fromGregorian(2026, 12, 7)

        assertEquals(1405, date.year)
        assertEquals(9, date.month)
        assertEquals(16, date.day)
    }

    @Test
    fun theMonthNamesArePersian() {
        assertEquals("فروردین", JalaliDate.monthName(1))
        assertEquals("اسفند", JalaliDate.monthName(12))
    }

    @Test
    fun theMonthLabelUsesPersianDigits() {
        assertEquals("آذر ۱۴۰۵", JalaliDate.monthLabel(1405, 9))
    }

    @Test
    fun anOutOfRangeMonthFallsBackInsteadOfCrashing() {
        assertEquals("فروردین", JalaliDate.monthName(0))
        assertEquals("اسفند", JalaliDate.monthName(99))
    }
}
