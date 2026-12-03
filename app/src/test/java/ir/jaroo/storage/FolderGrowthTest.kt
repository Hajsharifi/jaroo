package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderGrowthTest {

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
    fun reportsTheFolderThatGrewMostFirst() {
        val previous = listOf(
            file("/DCIM/Camera/a.jpg", 100),
            file("/Download/b.zip", 100)
        )
        val current = listOf(
            file("/DCIM/Camera/a.jpg", 100),
            file("/DCIM/Camera/c.jpg", 900),
            file("/Download/b.zip", 100)
        )

        val growth = FolderGrowthCalculator.compare(previous, current)

        assertEquals("/DCIM/Camera", growth.first().path)
        assertEquals(900L, growth.first().deltaBytes)
        assertEquals(1, growth.first().addedCount)
    }

    @Test
    fun removedFilesShowAsNegativeGrowth() {
        val previous = listOf(file("/DCIM/Camera/a.jpg", 500))
        val current = emptyList<ScannedFile>()

        val growth = FolderGrowthCalculator.compare(previous, current)

        assertEquals(-500L, growth.first().deltaBytes)
        assertEquals(1, growth.first().removedCount)
    }
}
