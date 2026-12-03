package ir.jaroo.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class ApkComparisonTest {

    @Test
    fun notInstalledIsReported() {
        assertEquals(
            ApkStatus.NOT_INSTALLED,
            ApkComparison.compare(null, 10, null, "aa")
        )
    }

    @Test
    fun higherVersionIsNewer() {
        assertEquals(ApkStatus.NEWER, ApkComparison.compare(10, 11, "aa", "aa"))
    }

    @Test
    fun sameVersionIsSame() {
        assertEquals(ApkStatus.SAME, ApkComparison.compare(10, 10, "aa", "aa"))
    }

    @Test
    fun lowerVersionIsOlder() {
        assertEquals(ApkStatus.OLDER, ApkComparison.compare(10, 9, "aa", "aa"))
    }

    @Test
    fun differentSignerWinsOverVersion() {
        assertEquals(
            ApkStatus.DIFFERENT_SIGNER,
            ApkComparison.compare(10, 11, "aa", "bb")
        )
    }
}
