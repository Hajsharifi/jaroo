package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regression tests for the app-storage merge.
 *
 * Bug: the provider used to stop at the first storage volume that returned rows,
 * so an app's private data (internal volume) and its media (shared-storage volume)
 * were never added together.
 */
class AppStorageMergerTest {

    private val internalVolume = AppStorageVolumes.INTERNAL_UUID
    private val sharedVolume = AppStorageVolumes.PRIMARY_PHYSICAL_UUID

    private fun entry(
        pkg: String,
        data: Long = 0,
        cache: Long = 0,
        app: Long = 0,
        label: String = pkg
    ) = AppStorageEntry(pkg, label, data, cache, app)

    @Test
    fun samePackageOnTwoVolumesIsSummed() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.x", data = 100, cache = 10)),
                sharedVolume to listOf(entry("com.x", data = 900, cache = 5))
            )
        )

        assertEquals(1, merged.size)
        assertEquals(1000L, merged.first().dataBytes)
        assertEquals(15L, merged.first().cacheBytes)
    }

    @Test
    fun apkSizeIsSummedAcrossVolumes() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.x", app = 40)),
                sharedVolume to listOf(entry("com.x"))
            )
        )

        assertEquals(40L, merged.first().appBytes)
        assertEquals(40L, merged.first().totalBytes)
    }

    @Test
    fun packagesMissingOnOneVolumeAreKept() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.a", data = 10)),
                sharedVolume to listOf(entry("com.b", data = 20))
            )
        )

        assertEquals(listOf("com.a", "com.b"), merged.map { it.packageName }.sorted())
    }

    @Test
    fun aPackageThatOnlyExistsOnOneVolumeIsNotDropped() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.a", data = 10)),
                sharedVolume to emptyList<AppStorageEntry>()
            )
        )

        assertEquals(listOf("com.a"), merged.map { it.packageName })
    }

    @Test
    fun aReadableLabelWinsOverTheRawPackageName() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.x", data = 1, label = "نام فارسی")),
                sharedVolume to listOf(entry("com.x", data = 1))
            )
        )

        assertEquals("نام فارسی", merged.first().label)
    }

    @Test
    fun aRawPackageNameIsKeptWhenNoVolumeKnowsABetterOne() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.x", data = 1)),
                sharedVolume to listOf(entry("com.x", data = 1))
            )
        )

        assertEquals("com.x", merged.first().label)
    }

    @Test
    fun emptyInputProducesNoEntries() {
        assertEquals(emptyList<AppStorageEntry>(), AppStorageMerger.merge(emptyMap()))
    }

    @Test
    fun totalOfAMergedEntryAddsUpEveryByteKind() {
        val merged = AppStorageMerger.merge(
            mapOf(
                internalVolume to listOf(entry("com.x", data = 100, cache = 10, app = 30)),
                sharedVolume to listOf(entry("com.x", data = 900, cache = 5))
            )
        )

        assertEquals(1045L, merged.first().totalBytes)
    }
}
