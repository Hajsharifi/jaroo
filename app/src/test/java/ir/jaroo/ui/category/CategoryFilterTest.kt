package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.FileKind
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryFilterTest {

    @Test
    fun visibleFilesFollowTheKindFilter() {
        val photo = ScannedFile(
            id = 1,
            path = "/a.jpg",
            name = "a.jpg",
            sizeBytes = 10,
            lastModifiedEpochMs = 1,
            mimeType = null,
            kind = "PHOTO",
            width = null,
            height = null,
            durationMs = null,
            scanSessionId = 1
        )
        val document = photo.copy(id = 2, path = "/b.pdf", name = "b.pdf", kind = "DOCUMENT")

        val state = CategoryUiState(
            tag = "LARGE_FILE",
            files = listOf(photo, document),
            kindFilter = FileKind.PHOTO
        )

        assertEquals(listOf(photo), state.visibleFiles)
    }
}
