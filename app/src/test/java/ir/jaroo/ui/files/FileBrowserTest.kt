package ir.jaroo.ui.files

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.FileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileBrowserTest {

    private fun file(path: String, size: Long, date: Long, kind: String) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = date,
        mimeType = null,
        kind = kind,
        width = null,
        height = null,
        durationMs = null,
        scanSessionId = 1
    )

    @Test
    fun filtersByKindQueryAndFolder() {
        val files = listOf(
            file("/DCIM/Sea.JPG", 10, 1, "PHOTO"),
            file("/DCIM/report.pdf", 20, 2, "DOCUMENT"),
            file("/Download/report.zip", 30, 3, "ARCHIVE")
        )

        assertEquals(
            listOf("/DCIM/Sea.JPG"),
            FileBrowser.visible(files, FileKind.PHOTO, "", null).map { it.path }
        )
        assertEquals(2, FileBrowser.visible(files, null, "REPORT", null).size)
        assertEquals(
            listOf("/DCIM/Sea.JPG", "/DCIM/report.pdf"),
            FileBrowser.visible(files, null, "", "/DCIM").map { it.path }
        )
    }

    @Test
    fun persianSearchIgnoresArabicLettersAndZwnj() {
        val files = listOf(
            file("/DCIM/عكس-ساحل.jpg", 10, 1, "PHOTO"),
            file("/DCIM/گزارش\u200cمالی.pdf", 20, 2, "DOCUMENT")
        )

        assertEquals(1, FileBrowser.visible(files, null, "عکس", null).size)
        assertEquals(1, FileBrowser.visible(files, null, "گزارش مالی", null).size)
    }

    @Test
    fun sortsBySizeDateAndName() {
        val small = file("/a.jpg", 10, 2, "PHOTO")
        val large = file("/b.jpg", 30, 1, "PHOTO")

        assertEquals(listOf(large, small), FileBrowser.sorted(listOf(small, large), FileSort.SIZE))
        assertEquals(listOf(small, large), FileBrowser.sorted(listOf(small, large), FileSort.DATE))
        assertEquals(listOf(small, large), FileBrowser.sorted(listOf(large, small), FileSort.NAME))
    }

    @Test
    fun folderTotalsUseTheImmediateParent() {
        val files = listOf(
            file("/DCIM/a.jpg", 10, 1, "PHOTO"),
            file("/DCIM/b.jpg", 20, 1, "PHOTO"),
            file("/Download/c.zip", 5, 1, "ARCHIVE")
        )

        val folders = FileBrowser.folders(files)

        assertEquals("/DCIM", folders.first().path)
        assertEquals(2, folders.first().count)
        assertEquals(30L, folders.first().bytes)
    }

    @Test
    fun changesReportAddedRemovedAndGrownOnce() {
        val previous = listOf(
            file("/a.jpg", 10, 1, "PHOTO"),
            file("/b.jpg", 10, 1, "PHOTO")
        )
        val latest = listOf(
            file("/a.jpg", 20, 1, "PHOTO"),
            file("/c.jpg", 10, 1, "PHOTO")
        )

        val changes = FileBrowser.changes(previous, latest)

        assertEquals(listOf("/c.jpg"), changes.added.map { it.path })
        assertEquals(listOf("/b.jpg"), changes.removed.map { it.path })
        assertEquals(listOf("/a.jpg"), changes.grown.map { it.path })
        assertTrue(changes.added.none { it.path == "/a.jpg" })
    }
}
