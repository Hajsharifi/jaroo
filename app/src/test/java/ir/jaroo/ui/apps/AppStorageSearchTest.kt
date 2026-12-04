package ir.jaroo.ui.apps

import ir.jaroo.util.AppStorageEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class AppStorageSearchTest {

    private val camera = AppStorageEntry("com.android.camera", "دوربین", dataBytes = 10)
    private val telegram = AppStorageEntry("org.telegram.messenger", "تلگرام", dataBytes = 20)

    @Test
    fun anEmptyQueryKeepsEverything() {
        assertEquals(listOf(camera, telegram), AppStorageSearch.filter(listOf(camera, telegram), ""))
    }

    @Test
    fun theDisplayNameFindsTheApp() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "دوربین"))
    }

    @Test
    fun thePackageNameFindsTheApp() {
        assertEquals(listOf(telegram), AppStorageSearch.filter(listOf(camera, telegram), "telegram"))
    }

    @Test
    fun theMatchIgnoresLetterCase() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "CAMERA"))
    }

    @Test
    fun surroundingSpacesDoNotChangeTheResult() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "  دوربین  "))
    }

    @Test
    fun aQueryWithoutAMatchLeavesTheListEmpty() {
        assertEquals(emptyList<AppStorageEntry>(), AppStorageSearch.filter(listOf(camera, telegram), "zzz"))
    }

    @Test
    fun anAppWhoseLabelEqualsItsPackageNameIsStillFound() {
        val raw = AppStorageEntry("com.raw.app", "com.raw.app", dataBytes = 5)

        assertEquals(listOf(raw), AppStorageSearch.filter(listOf(raw), "raw.app"))
    }
}