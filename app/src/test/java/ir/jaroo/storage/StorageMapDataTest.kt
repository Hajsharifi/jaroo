package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageMapDataTest {

    private fun file(path: String, size: Long) = ScannedFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = 0,
        mimeType = "image/jpeg",
        width = 1,
        height = 1,
        durationMs = null,
        scanSessionId = 1
    )

    @Test
    fun groupsByTopLevelFolderAndSortsBySize() {
        val root = "/storage/emulated/0"
        val files = listOf(
            file("$root/DCIM/Camera/a.jpg", 100),
            file("$root/DCIM/Camera/b.jpg", 200),
            file("$root/Download/c.zip", 50)
        )

        val items = StorageMapData.topFolders(files, root)

        assertEquals(listOf("DCIM", "Download"), items.map { it.label })
        assertEquals(300L, items.first().sizeBytes)
    }
}
