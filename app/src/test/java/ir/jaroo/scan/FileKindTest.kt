package ir.jaroo.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {

    @Test
    fun mimeWinsWhenItIsKnown() {
        assertEquals(FileKind.VIDEO, FileKinds.of("photo.jpg", "video/mp4"))
    }

    @Test
    fun classifiesByExtensionWhenMimeIsMissing() {
        assertEquals(FileKind.PHOTO, FileKinds.of("IMG_0001.JPG", null))
        assertEquals(FileKind.AUDIO, FileKinds.of("voice.ogg", null))
        assertEquals(FileKind.DOCUMENT, FileKinds.of("report.pdf", null))
        assertEquals(FileKind.ARCHIVE, FileKinds.of("backup.7z", null))
        assertEquals(FileKind.APK, FileKinds.of("app.apk", null))
    }

    @Test
    fun doubleExtensionUsesTheLastOne() {
        assertEquals(FileKind.ARCHIVE, FileKinds.of("logs.tar.gz", null))
    }

    @Test
    fun unknownAndMissingExtensionsAreOther() {
        assertEquals(FileKind.OTHER, FileKinds.of("blob.bin", null))
        assertEquals(FileKind.OTHER, FileKinds.of("README", null))
    }
}
