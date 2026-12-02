package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashGuardTest {

    private fun file(id: Long, path: String) = ScannedFile(
        id = id,
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = 10,
        lastModifiedEpochMs = 1,
        mimeType = "image/jpeg",
        width = null,
        height = null,
        durationMs = null,
        scanSessionId = 1
    )

    private val group = DuplicateGroupView(
        members = listOf(file(1, "/keep.jpg"), file(2, "/extra.jpg")),
        keepId = 1
    )

    @Test
    fun allowsTrashingOnlyTheExtraCopyWhenKeepExists() {
        assertTrue(
            TrashGuard.canTrash(listOf(file(2, "/extra.jpg")), listOf(group)) { true }
        )
    }

    @Test
    fun refusesWhenKeepIsMissing() {
        assertFalse(
            TrashGuard.canTrash(listOf(file(2, "/extra.jpg")), listOf(group)) { false }
        )
    }

    @Test
    fun refusesTrashingTheKeep() {
        assertFalse(
            TrashGuard.canTrash(listOf(file(1, "/keep.jpg")), listOf(group)) { true }
        )
    }

    @Test
    fun refusesTrashingTheWholeGroup() {
        assertFalse(
            TrashGuard.canTrash(
                listOf(file(1, "/keep.jpg"), file(2, "/extra.jpg")),
                listOf(group)
            ) { true }
        )
    }
}
