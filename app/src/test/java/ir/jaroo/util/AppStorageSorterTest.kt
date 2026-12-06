package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStorageSorterTest {

    private val a = AppStorageEntry("com.a", "A", dataBytes = 10, cacheBytes = 900)
    private val b = AppStorageEntry("com.b", "B", dataBytes = 500, cacheBytes = 10)
    private val c = AppStorageEntry("com.c", "C", dataBytes = 100, cacheBytes = 100)

    @Test
    fun totalSortPutsTheBiggestFirst() {
        assertEquals(
            listOf("com.a", "com.b", "com.c"),
            AppStorageSorter.sort(listOf(a, b, c), AppStorageSort.TOTAL).map { it.packageName }
        )
    }

    @Test
    fun cacheSortPutsTheBiggestCacheFirst() {
        assertEquals(
            listOf("com.a", "com.c", "com.b"),
            AppStorageSorter.sort(listOf(a, b, c), AppStorageSort.CACHE).map { it.packageName }
        )
    }

    @Test
    fun dataSortPutsTheBiggestDataFirst() {
        assertEquals(
            listOf("com.b", "com.c", "com.a"),
            AppStorageSorter.sort(listOf(a, b, c), AppStorageSort.DATA).map { it.packageName }
        )
    }

    @Test
    fun tiesAreBrokenByLabel() {
        val x = AppStorageEntry("com.x", "ب", dataBytes = 10)
        val y = AppStorageEntry("com.y", "آ", dataBytes = 10)

        assertEquals(
            listOf("com.y", "com.x"),
            AppStorageSorter.sort(listOf(x, y), AppStorageSort.DATA).map { it.packageName }
        )
    }
}
