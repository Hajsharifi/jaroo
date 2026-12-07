package ir.jaroo.scan.detect

import ir.jaroo.scan.RawFile
import ir.jaroo.scan.metadata.FileMeta
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeuristicTaggersTest {

    private val now = 1_700_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun file(
        path: String,
        size: Long = 1000,
        ageDays: Long = 0
    ) = RawFile(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        lastModifiedEpochMs = now - ageDays * day
    )

    private fun tags(
        file: RawFile,
        meta: FileMeta? = null,
        config: TagConfig = TagConfig(),
        installed: Set<String> = emptySet(),
        blurScore: Double? = null,
        apkResolver: (String) -> String? = { null }
    ) = HeuristicTaggers.tagsFor(file, meta, now, config, installed, blurScore, apkResolver)

    @Test
    fun oldScreenshotDetected() {
        val f = file("/storage/emulated/0/DCIM/Screenshots/screenshot_1.png", ageDays = 40)
        assertTrue(FileCategory.OLD_SCREENSHOT in tags(f))
    }

    @Test
    fun screenshotFolderVariantsAreDetected() {
        val pictures = file("/storage/emulated/0/Pictures/Screenshots/shot.png", ageDays = 40)
        val renamed = file("/storage/emulated/0/DCIM/Screenshots_2024/shot.png", ageDays = 40)
        assertTrue(FileCategory.OLD_SCREENSHOT in tags(pictures))
        assertTrue(FileCategory.OLD_SCREENSHOT in tags(renamed))
    }

    @Test
    fun recentScreenshotNotDetected() {
        val f = file("/storage/emulated/0/DCIM/Screenshots/screenshot_1.png", ageDays = 5)
        assertFalse(FileCategory.OLD_SCREENSHOT in tags(f))
    }

    @Test
    fun oldDownloadDetected() {
        val f = file("/storage/emulated/0/Download/archive.zip", ageDays = 120)
        assertTrue(FileCategory.OLD_DOWNLOAD in tags(f))
    }

    @Test
    fun freshDownloadNotDetected() {
        val f = file("/storage/emulated/0/Download/archive.zip", ageDays = 2)
        assertFalse(FileCategory.OLD_DOWNLOAD in tags(f))
    }

    @Test
    fun oldArchiveDetected() {
        val f = file("/storage/emulated/0/Documents/backup.zip", ageDays = 200)
        assertTrue(
            FileCategory.OLD_ARCHIVE in tags(f, FileMeta(mimeType = "application/zip"))
        )
    }

    @Test
    fun freshArchiveIsNotAnOldArchive() {
        val f = file("/storage/emulated/0/Documents/backup.zip", ageDays = 10)
        assertFalse(
            FileCategory.OLD_ARCHIVE in tags(f, FileMeta(mimeType = "application/zip"))
        )
    }

    @Test
    fun anOldDocumentIsNotAnOldArchive() {
        val f = file("/storage/emulated/0/Documents/report.pdf", ageDays = 400)
        assertFalse(
            FileCategory.OLD_ARCHIVE in tags(f, FileMeta(mimeType = "application/pdf"))
        )
    }

    @Test
    fun largeFileDetected() {
        val f = file("/storage/emulated/0/Movies/movie.mp4", size = 150L * 1024 * 1024)
        assertTrue(FileCategory.LARGE_FILE in tags(f))
    }

    @Test
    fun largeVideoDetected() {
        val f = file("/storage/emulated/0/Movies/movie.mp4", size = 250L * 1024 * 1024)
        val meta = FileMeta(mimeType = "video/mp4", durationMs = 60_000)
        assertTrue(FileCategory.LARGE_VIDEO in tags(f, meta))
    }

    @Test
    fun installedApkDetected() {
        val f = file("/storage/emulated/0/Download/app.apk", size = 20L * 1024 * 1024)
        val result = tags(f, installed = setOf("com.example.app")) {
            if (it.endsWith("app.apk")) "com.example.app" else null
        }
        assertTrue(FileCategory.INSTALLED_APK in result)
    }

    @Test
    fun uninstalledApkNotDetected() {
        val f = file("/storage/emulated/0/Download/app.apk", size = 20L * 1024 * 1024)
        val result = tags(f, installed = setOf("com.other")) {
            if (it.endsWith("app.apk")) "com.example.app" else null
        }
        assertFalse(FileCategory.INSTALLED_APK in result)
    }

    @Test
    fun otherAppMediaDetected() {
        val f = file("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/photo.jpg")
        assertTrue(FileCategory.OTHER_APP_MEDIA in tags(f))
    }

    @Test
    fun ownMediaNotFlaggedAsOtherApp() {
        val f = file("/storage/emulated/0/Android/media/ir.jaroo/trash/x.jpg")
        assertFalse(FileCategory.OTHER_APP_MEDIA in tags(f))
    }

    @Test
    fun blurryCameraPhotoDetected() {
        val f = file("/storage/emulated/0/DCIM/Camera/IMG_1.jpg")
        val meta = FileMeta(mimeType = "image/jpeg", width = 4000, height = 3000)
        assertTrue(FileCategory.BLURRY in tags(f, meta, blurScore = 10.0))
    }

    @Test
    fun blurryScreenshotNotScored() {
        val f = file("/storage/emulated/0/DCIM/Screenshots/shot.png")
        val meta = FileMeta(mimeType = "image/png", width = 1080, height = 2400)
        assertFalse(FileCategory.BLURRY in tags(f, meta, blurScore = 1.0))
    }

    @Test
    fun sharpPhotoNotBlurry() {
        val f = file("/storage/emulated/0/DCIM/Camera/IMG_2.jpg")
        val meta = FileMeta(mimeType = "image/jpeg")
        assertFalse(FileCategory.BLURRY in tags(f, meta, blurScore = 900.0))
    }

    @Test
    fun aVideoOlderThanAYearIsSuggested() {
        val f = file("/storage/emulated/0/Movies/old.mp4", ageDays = 400)
        val meta = FileMeta(mimeType = "video/mp4")

        assertTrue(FileCategory.OLD_VIDEO in tags(f, meta))
    }

    @Test
    fun aRecentVideoIsNotSuggestedAsOld() {
        val f = file("/storage/emulated/0/Movies/new.mp4", ageDays = 10)
        val meta = FileMeta(mimeType = "video/mp4")

        assertFalse(FileCategory.OLD_VIDEO in tags(f, meta))
    }

    @Test
    fun aLargeAudioFileIsSuggested() {
        val f = file("/storage/emulated/0/Podcasts/ep.mp3", size = 80L * 1024 * 1024)
        val meta = FileMeta(mimeType = "audio/mpeg")

        assertTrue(FileCategory.LARGE_AUDIO in tags(f, meta))
    }

    @Test
    fun aSmallAudioFileIsNotSuggested() {
        val f = file("/storage/emulated/0/Podcasts/short.mp3", size = 2L * 1024 * 1024)
        val meta = FileMeta(mimeType = "audio/mpeg")

        assertFalse(FileCategory.LARGE_AUDIO in tags(f, meta))
    }
}