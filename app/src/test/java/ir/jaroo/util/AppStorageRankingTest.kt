package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStorageRankingTest {

    private fun entry(pkg: String, data: Long, cache: Long = 0) =
        AppStorageEntry(pkg, pkg, data, cache)

    @Test
    fun zeroSizedAppsAreDropped() {
        val ranked = AppStorageRanking.rank(listOf(entry("a", 0), entry("b", 10)))
        assertEquals(listOf("b"), ranked.map { it.packageName })
    }

    @Test
    fun largestTotalComesFirst() {
        val ranked = AppStorageRanking.rank(
            listOf(entry("small", 10), entry("big", 5, 100), entry("mid", 50))
        )
        assertEquals(listOf("big", "mid", "small"), ranked.map { it.packageName })
    }

    @Test
    fun totalSumsDataAndCache() {
        assertEquals(115L, AppStorageRanking.total(listOf(entry("a", 10, 5), entry("b", 100))))
    }

    @Test
    fun totalIncludesTheApkSize() {
        val entry = AppStorageEntry("a", "a", dataBytes = 10, cacheBytes = 5, appBytes = 20)
        assertEquals(35L, entry.totalBytes)
    }

    @Test
    fun byDefaultEveryAppIsRanked() {
        val entries = (1..120).map {
            AppStorageEntry("com.app$it", "App $it", dataBytes = it.toLong())
        }

        assertEquals(120, AppStorageRanking.rank(entries).size)
    }

    @Test
    fun anExplicitLimitStillWorks() {
        val entries = (1..120).map {
            AppStorageEntry("com.app$it", "App $it", dataBytes = it.toLong())
        }

        assertEquals(10, AppStorageRanking.rank(entries, limit = 10).size)
    }
}
