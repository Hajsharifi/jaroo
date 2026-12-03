package ir.jaroo.search

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataFilterTest {

    private fun file(
        name: String,
        path: String = "/storage/emulated/0/DCIM/$name",
        size: Long = 1_000_000,
        kind: String = "PHOTO",
        modified: Long = 1_700_000_000_000L,
        blur: Double? = 150.0
    ) = ScannedFile(
        path = path,
        name = name,
        sizeBytes = size,
        lastModifiedEpochMs = modified,
        mimeType = "image/jpeg",
        kind = kind,
        width = 100,
        height = 100,
        durationMs = null,
        blurScore = blur,
        scanSessionId = 1
    )

    @Test
    fun kindAndSizeFiltersCombine() {
        val query = MetadataQuery(kinds = setOf(ir.jaroo.scan.FileKind.PHOTO), minBytes = 2_000_000)
        val small = file("small.jpg", size = 1_000_000)
        val big = file("big.jpg", size = 3_000_000)
        val video = file("clip.mp4", size = 3_000_000, kind = "VIDEO")

        val result = MetadataFilter.apply(listOf(small, big, video), query)

        assertEquals(listOf("big.jpg"), result.map { it.name })
    }

    @Test
    fun screenshotFilterUsesPathAndName() {
        val query = MetadataQuery(screenshot = true)
        val shot = file("Screenshot_1.png", path = "/storage/emulated/0/Pictures/Screenshot_1.png")
        val photo = file("IMG_1.jpg")

        assertTrue(MetadataFilter.matches(shot, query))
        assertFalse(MetadataFilter.matches(photo, query))
    }

    @Test
    fun textMatchesNameOrPath() {
        val query = MetadataQuery(text = "قرارداد")
        assertTrue(MetadataFilter.matches(file("قرارداد.pdf", kind = "DOCUMENT"), query))
        assertFalse(MetadataFilter.matches(file("photo.jpg"), query))
    }

    @Test
    fun duplicateFilterUsesTheProvidedPaths() {
        val query = MetadataQuery(duplicate = true)
        val a = file("a.jpg")
        val b = file("b.jpg")
        val result = MetadataFilter.apply(listOf(a, b), query, duplicatePaths = setOf(a.path))
        assertEquals(listOf("a.jpg"), result.map { it.name })
    }
}
