package ir.jaroo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which storage volumes must be queried.
 *
 * Android only reports an app's media (Android/media/<pkg>) when the queried
 * volume hosts the primary shared storage, and only reports its private data
 * when the queried volume is the default internal storage. Both are needed.
 */
class AppStorageVolumesTest {

    @Test
    fun internalVolumeIsAlwaysQueried() {
        val candidates = AppStorageVolumes.candidates(primaryVolumeUuid = null, sharedStorageUuid = null)

        assertEquals(AppStorageVolumes.INTERNAL_UUID, candidates.first().uuid)
        assertEquals(AppStorageVolumes.Kind.INTERNAL, candidates.first().kind)
    }

    @Test
    fun sharedStorageVolumeIsQueriedToo() {
        val candidates = AppStorageVolumes.candidates(
            primaryVolumeUuid = null,
            sharedStorageUuid = "11111111-2222-3333-4444-555555555555"
        )

        assertTrue(candidates.any { it.uuid == "11111111-2222-3333-4444-555555555555" })
        assertEquals(AppStorageVolumes.Kind.SHARED, candidates.first { it.kind == AppStorageVolumes.Kind.SHARED }.kind)
    }

    @Test
    fun primaryPhysicalVolumeIsUsedWhenNoSharedUuidIsKnown() {
        val candidates = AppStorageVolumes.candidates(primaryVolumeUuid = null, sharedStorageUuid = null)

        assertTrue(candidates.any { it.uuid == AppStorageVolumes.PRIMARY_PHYSICAL_UUID })
    }

    @Test
    fun duplicateUuidsAreOnlyQueriedOnce() {
        val candidates = AppStorageVolumes.candidates(
            primaryVolumeUuid = AppStorageVolumes.INTERNAL_UUID,
            sharedStorageUuid = AppStorageVolumes.INTERNAL_UUID
        )

        assertEquals(
            candidates.size,
            candidates.map { it.uuid }.distinct().size
        )
    }

    @Test
    fun blankUuidsAreIgnored() {
        val candidates = AppStorageVolumes.candidates(primaryVolumeUuid = "  ", sharedStorageUuid = "")

        assertTrue(candidates.all { it.uuid.isNotBlank() })
    }

    @Test
    fun theSameSharedVolumeIsNotAddedTwice() {
        val shared = "11111111-2222-3333-4444-555555555555"
        val candidates = AppStorageVolumes.candidates(
            primaryVolumeUuid = shared,
            sharedStorageUuid = shared
        )

        assertEquals(1, candidates.count { it.uuid == shared })
    }
}
