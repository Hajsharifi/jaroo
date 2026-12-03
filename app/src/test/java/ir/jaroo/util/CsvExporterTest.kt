package ir.jaroo.util

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    private fun file(name: String, path: String, mime: String? = "image/jpeg") = ScannedFile(
        id = 1,
        path = path,
        name = name,
        sizeBytes = 42,
        lastModifiedEpochMs = 1000,
        mimeType = mime,
        width = 1,
        height = 1,
        durationMs = null,
        kind = "PHOTO",
        scanSessionId = 1
    )

    @Test
    fun plainValuesAreNotQuoted() {
        assertEquals("photo.jpg", CsvExporter.escape("photo.jpg"))
    }

    @Test
    fun commasQuotesAndNewlinesAreEscaped() {
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvExporter.escape("line1\nline2"))
    }

    @Test
    fun renderStartsWithHeaderAndOneRowPerFile() {
        val text = CsvExporter.render(
            listOf(file("a,b.jpg", "/x/a,b.jpg"), file("c.jpg", "/x/c.jpg"))
        )
        val lines = text.trim().split('\n')
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("name,path,size_bytes"))
        assertTrue(lines[1].contains("\"a,b.jpg\""))
    }
}
