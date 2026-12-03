package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryTest {

    @Test
    fun newestQueryComesFirst() {
        assertEquals(listOf("b", "a"), SearchHistory.add(listOf("a"), "b"))
    }

    @Test
    fun duplicateIsMovedToTheFront() {
        assertEquals(listOf("a", "b"), SearchHistory.add(listOf("b", "a"), "a"))
    }

    @Test
    fun blankQueryIsIgnored() {
        assertEquals(listOf("a"), SearchHistory.add(listOf("a"), "   "))
    }

    @Test
    fun historyIsCapped() {
        val result = SearchHistory.add(listOf("1", "2", "3"), "4", max = 3)
        assertEquals(listOf("4", "1", "2"), result)
    }
}
