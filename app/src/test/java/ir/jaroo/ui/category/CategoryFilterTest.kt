package ir.jaroo.ui.category

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.FileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun otherAppMediaIsDetected() {
        val file = ScannedFile(
            id = 1,
            path = "/storage/emulated/0/Android/media/com.whatsapp/Media/a.jpg",
            name = "a.jpg",
            sizeBytes = 10,
            lastModifiedEpochMs = 1,
            mimeType = "image/jpeg",
            kind = "PHOTO",
            width = null,
            height = null,
            durationMs = null,
            scanSessionId = 1
        )

        assertTrue(
            CategoryUiState(tag = "DUPLICATE_EXACT", files = listOf(file)).hasOtherAppMedia
        )
    }
}
