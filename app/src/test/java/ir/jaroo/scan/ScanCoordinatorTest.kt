package ir.jaroo.scan

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.BlurScoreProvider
import ir.jaroo.scan.detect.DefaultFileHasherWrapper
import ir.jaroo.scan.detect.FileHasherWrapper
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.FileMeta
import ir.jaroo.scan.metadata.MediaMetadataReader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanCoordinatorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: JarooDatabase
    private lateinit var fileRepo: FileRepository
    private lateinit var scanRepo: ScanRepository
    private var sessionId: Long = 0L

    private class FakeMetadataReader : MediaMetadataReader {
        override suspend fun read(path: String): FileMeta? = FileMeta(mimeType = "image/jpeg")
    }

    private class FakeApkInspector(
        private val installed: Set<String>,
        private val names: Map<String, String>,
        private val installedVersions: Map<String, Long> = emptyMap(),
        private val apkVersions: Map<String, Long> = emptyMap()
    ) : ApkInspector {
        override fun installedPackages() = installed
        override fun packageName(apkPath: String) = names[apkPath]
        override fun installedVersionCode(packageName: String) = installedVersions[packageName]
        override fun apkVersionCode(apkPath: String) = apkVersions[apkPath]
    }

    private class FakeBlurScorer(private val value: Double? = 10.0) : BlurScoreProvider {
        var calls = 0
        override fun score(path: String): Double? {
            calls++
            return value
        }
    }

    private class CountingHasher : FileHasherWrapper {
        var partialCalls = 0
        var fullCalls = 0
        private val delegate = DefaultFileHasherWrapper
        override fun partialHash(file: File): String {
            partialCalls++
            return delegate.partialHash(file)
        }
        override fun fullHash(file: File): String {
            fullCalls++
            return delegate.fullHash(file)
        }
    }

    @Before
    fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        fileRepo = FileRepository(db)
        scanRepo = ScanRepository(db)
        sessionId = scanRepo.createSession(ScanSession(startedAt = System.currentTimeMillis()))
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun write(relative: String, size: Int = 400 * 1024, seed: Int = 1): File {
        val f = File(tmp.root, relative)
        f.parentFile?.mkdirs()
        f.writeBytes(ByteArray(size) { ((seed + it) % 251).toByte() })
        return f
    }

    private fun coordinator(
        config: ScanConfig = ScanConfig(
            rootPath = tmp.root.absolutePath,
            minFileSizeBytes = 1024
        ),
        hasher: FileHasherWrapper = DefaultFileHasherWrapper,
        imageHashes: ir.jaroo.scan.detect.ImageHashProvider =
            ir.jaroo.scan.detect.AndroidImageHashProvider,
        metadataReader: MediaMetadataReader = FakeMetadataReader(),
        emptyFolders: EmptyFolderRepository? = null,
        apkInspector: ApkInspector? = null,
        blurScorer: BlurScoreProvider = FakeBlurScorer(),
        cancelled: () -> Boolean = { false },
        clock: () -> Long = System::currentTimeMillis
    ) = ScanCoordinator(
        enumerator = FileEnumerator(config),
        config = config,
        tagConfig = TagConfig(largeFileBytes = 1024),
        fileRepository = fileRepo,
        scanRepository = scanRepo,
        metadataReader = metadataReader,
        hasher = hasher,
        imageHashes = imageHashes,
        emptyFolderRepository = emptyFolders,
        apkInspector = apkInspector,
        blurScorer = blurScorer,
        clock = clock,
        isCancelled = cancelled,
        progressEvery = 1
    )




    @Test
    fun tagsOnlyApksWhosePackageIsInstalled() = runBlocking {
        val installed = write("Download/installed.apk", size = 2048)
        val other = write("Download/other.apk", size = 2048)
        val inspector = FakeApkInspector(
            installed = setOf("com.example.app"),
            names = mapOf(
                installed.absolutePath to "com.example.app",
                other.absolutePath to "com.example.other"
            ),
            installedVersions = mapOf("com.example.app" to 1L),
            apkVersions = mapOf(
                installed.absolutePath to 1L,
                other.absolutePath to 1L
            )
        )

        coordinator(apkInspector = inspector).scan(sessionId)

        val tagged = fileRepo.filesByTag("INSTALLED_APK", sessionId).map { it.path }
        assertEquals(listOf(installed.absolutePath), tagged)
    }

    @Test
    fun cameraPhotosGetABlurScoreAndTag() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        val scorer = FakeBlurScorer(10.0)

        coordinator(blurScorer = scorer).scan(sessionId)

        val file = fileRepo.getAllFilesBySession(sessionId).single()
        assertEquals(10.0, file.blurScore!!, 0.001)
        assertEquals(1, fileRepo.filesByTag("BLURRY", sessionId).size)
    }

    @Test
    fun screenshotsAreNotScoredForBlur() = runBlocking {
        write("Pictures/Screenshots/shot.png", seed = 1)
        val scorer = FakeBlurScorer(10.0)

        coordinator(blurScorer = scorer).scan(sessionId)

        assertEquals(0, scorer.calls)
    }

    @Test
    fun doesNotTagAnApkNewerThanTheInstalledApp() = runBlocking {
        val apk = write("Download/newer.apk", size = 2048)
        val inspector = FakeApkInspector(
            installed = setOf("com.example.app"),
            names = mapOf(apk.absolutePath to "com.example.app"),
            installedVersions = mapOf("com.example.app" to 1L),
            apkVersions = mapOf(apk.absolutePath to 2L)
        )

        coordinator(apkInspector = inspector).scan(sessionId)

        assertTrue(fileRepo.filesByTag("INSTALLED_APK", sessionId).isEmpty())
    }

    @Test
    fun completeScanPersistsEmptyFolders() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        File(tmp.root, "empty/nested").mkdirs()
        val folders = EmptyFolderRepository(db)

        coordinator(emptyFolders = folders).scan(sessionId)

        val saved = folders.getBySession(sessionId)
        assertEquals(1, saved.size)
        assertEquals(File(tmp.root, "empty").absolutePath, saved.single().path)
    }

    @Test
    fun cancelledScanKeepsThePreviousEmptyFolderList() = runBlocking {
        File(tmp.root, "first").mkdirs()
        val folders = EmptyFolderRepository(db)
        coordinator(emptyFolders = folders).scan(sessionId)

        File(tmp.root, "second").mkdirs()
        coordinator(emptyFolders = folders, cancelled = { true }).scan(sessionId)

        assertEquals(listOf("first"), folders.getBySession(sessionId).map { it.name })
    }

    @Test
    fun scanStoresKindForDocumentsArchivesAndPhotos() = runBlocking {
        write("Documents/report.pdf", size = 2048)
        write("Download/backup.zip", size = 2048)
        write("DCIM/photo.jpg", size = 2048)

        coordinator().scan(sessionId)

        val byName = fileRepo.getAllFilesBySession(sessionId).associateBy { it.name }
        assertEquals("DOCUMENT", byName.getValue("report.pdf").kind)
        assertEquals("ARCHIVE", byName.getValue("backup.zip").kind)
        assertEquals("PHOTO", byName.getValue("photo.jpg").kind)
    }

    @Test
    fun scanClassifiesAudioByExtension() = runBlocking {
        write("Music/song.ogg", size = 2048)

        coordinator(
            metadataReader = object : MediaMetadataReader {
                override suspend fun read(path: String): FileMeta? = null
            }
        ).scan(sessionId)

        assertEquals("AUDIO", fileRepo.getAllFilesBySession(sessionId).single().kind)
    }

    @Test
    fun fullScanPersistsFilesAndTags() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 1) // duplicate of a
        write("Download/old.zip", seed = 7)
        write("DCIM/c.jpg", seed = 42)

        val result = coordinator().scan(sessionId)

        assertTrue(result.completed)
        assertEquals(4, result.filesSeen)

        val files = fileRepo.getAllFilesBySession(sessionId)
        assertEquals(4, files.size)

        val dupTags = fileRepo.getTagStatsForSession(sessionId, listOf("DUPLICATE_EXACT"))
        assertEquals(1, dupTags.size)
        assertEquals(2, dupTags[0].count)

        assertEquals(1, scanRepo.countDuplicateGroupsBySession(sessionId))
    }

    @Test
    fun resumeReusesHashesForUnchangedFiles() = runBlocking {
        // Identical content, so the first pass really computes both hashes.
        write("DCIM/a.jpg", seed = 3)
        write("DCIM/b.jpg", seed = 3)

        val hasher = CountingHasher()
        coordinator(hasher = hasher).scan(sessionId)
        val firstPartials = hasher.partialCalls
        val firstFulls = hasher.fullCalls
        assertEquals(2, firstPartials)
        assertEquals(2, firstFulls)

        coordinator(hasher = hasher).scan(sessionId)

        assertEquals(2, hasher.partialCalls)
        assertEquals(2, hasher.fullCalls)

        val files = fileRepo.getAllFilesBySession(sessionId)
        assertEquals(2, files.size)
    }

    @Test
    fun secondCompleteScanReusesHashesFromPreviousSession() = runBlocking {
        write("DCIM/a.jpg", seed = 3)
        write("DCIM/b.jpg", seed = 3)
        val hasher = CountingHasher()
        coordinator(hasher = hasher).scan(sessionId)
        val partials = hasher.partialCalls
        val fulls = hasher.fullCalls
        val previous = fileRepo.getAllFilesBySession(sessionId).associateBy { it.path }
        val second = scanRepo.createSession(ScanSession(startedAt = 2))

        coordinator(hasher = hasher).scan(second, previousFiles = previous)

        assertEquals(partials, hasher.partialCalls)
        assertEquals(fulls, hasher.fullCalls)
        assertEquals(2, fileRepo.getAllFilesBySession(second).size)
        assertEquals(2, fileRepo.getAllFilesBySession(sessionId).size)
    }

    @Test
    fun aNewCopyOfAnAlreadyHashedFileIsStillDetected() = runBlocking {
        write("DCIM/a.jpg", seed = 3)
        write("DCIM/b.jpg", seed = 3)
        coordinator().scan(sessionId)
        write("DCIM/c.jpg", seed = 3)

        coordinator().scan(sessionId)

        assertEquals(3, fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).size)
    }

    @Test
    fun cancelKeepsPartialResults() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)
        write("DCIM/c.jpg", seed = 3)

        var seen = 0
        val result = coordinator(cancelled = {
            seen++ > 0
        }).scan(sessionId)

        assertTrue(result.cancelled)
        assertFalse(result.completed)

        val files = fileRepo.getAllFilesBySession(sessionId)
        assertTrue("expected some persisted files", files.isNotEmpty())
        assertTrue(files.size < 3)
    }

    @Test
    fun deletedFilesMarkedOnRescan() = runBlocking {
        val a = write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)

        coordinator().scan(sessionId)
        assertEquals(2, fileRepo.getAllFilesBySession(sessionId).size)

        a.delete()
        coordinator().scan(sessionId)

        val remaining = fileRepo.getAllFilesBySession(sessionId)
        assertEquals(1, remaining.size)
    }

    @Test
    fun countingEstablishesTotalAndEndsAtHundred() = runBlocking {
        repeat(5) { write("DCIM/f$it.jpg", seed = it + 1) }
        val seen = mutableListOf<ScanProgress>()

        val result = coordinator().scan(sessionId, onProgress = { seen += it })

        assertTrue(result.completed)
        assertEquals(5, result.filesSeen)
        assertEquals(5, seen.last().totalFiles)
        assertEquals(100f, seen.last().overallPercent, 0.01f)
        assertTrue(seen.any { it.phase == ScanPhase.COUNTING })
        assertTrue(seen.any { it.phase == ScanPhase.METADATA })
        assertTrue(seen.any { it.phase == ScanPhase.HASHING })
        assertTrue(seen.any { it.phase == ScanPhase.TAGGING })

        var previous = -1f
        seen.forEach { progress ->
            assertTrue(
                "percentage went backwards at ${progress.phase}: ${progress.overallPercent} after $previous",
                progress.overallPercent >= previous - 0.001f
            )
            previous = progress.overallPercent
        }
    }

    @Test
    fun countingUsesEstimateSoTheBarMovesBeforeTotalIsKnown() = runBlocking {
        repeat(300) { write("Pictures/p$it.jpg", size = 2048, seed = it + 1) }
        val counting = mutableListOf<ScanProgress>()

        coordinator().scan(
            sessionId,
            estimatedTotalFiles = { 1000 },
            onProgress = { if (it.phase == ScanPhase.COUNTING) counting += it }
        )

        assertTrue("expected counting progress", counting.isNotEmpty())
        assertTrue(
            "expected an intermediate counting percentage below the 5% ceiling",
            counting.any { it.overallPercent > 0f && it.overallPercent < 5f }
        )
    }

    @Test
    fun nearDuplicatesAreTaggedFromPerceptualHashes() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)
        write("DCIM/c.jpg", seed = 3)

        val hashes = object : ir.jaroo.scan.detect.ImageHashProvider {
            override fun perceptualHash(path: String): Long? = when {
                path.endsWith("a.jpg") -> 0L
                path.endsWith("b.jpg") -> 2L
                else -> 0x5555_5555_5555_5555L
            }
        }

        coordinator(imageHashes = hashes).scan(sessionId)

        val stats = fileRepo.getTagStatsForSession(sessionId, listOf("DUPLICATE_NEAR"))
        assertEquals(1, stats.size)
        assertEquals(2, stats[0].count)
    }

    @Test
    fun oldScreenshotsAreTaggedAndGoToTrash() = runBlocking {
        val now = 1_700_000_000_000L
        val shot = File(tmp.root, "DCIM/Screenshots/Screenshot_2024-05-01.png")
        shot.parentFile?.mkdirs()
        shot.writeBytes(ByteArray(400 * 1024) { 7 })
        shot.setLastModified(now - 60L * 24 * 60 * 60 * 1000)

        coordinator(clock = { now }).scan(sessionId)

        val tagged = fileRepo.filesByTag("OLD_SCREENSHOT", sessionId)
        assertEquals(1, tagged.size)

        val trashRoot = File(tmp.root, "trash")
        val manager = ir.jaroo.trash.TrashManager(
            trashRoot = trashRoot,
            repository = ir.jaroo.data.repo.TrashRepository(db),
            notifier = object : ir.jaroo.trash.MediaStoreNotifier {
                override fun onFileMoved(oldPath: String, newPath: String) = Unit
                override fun onFileDeleted(path: String) = Unit
            }
        )

        val result = manager.moveToTrash(tagged)

        assertEquals(1, result.moved)
        assertFalse(shot.exists())
        assertTrue(
            "a trashed screenshot must leave its category",
            fileRepo.filesByTag("OLD_SCREENSHOT", sessionId).isEmpty()
        )
    }

    @Test
    fun filesWithUniqueSizesAreNeverReadForHashes() = runBlocking {
        write("DCIM/a.jpg", size = 401 * 1024, seed = 1)
        write("DCIM/b.jpg", size = 402 * 1024, seed = 2)
        val hasher = CountingHasher()

        coordinator(hasher = hasher).scan(sessionId)

        assertEquals("unique sizes cannot be exact duplicates", 0, hasher.partialCalls)
        assertEquals(0, hasher.fullCalls)
        assertEquals(2, fileRepo.getAllFilesBySession(sessionId).size)
    }

    @Test
    fun sameSizeFilesWithDifferentPrefixesSkipTheFullHash() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)
        val hasher = CountingHasher()

        coordinator(hasher = hasher).scan(sessionId)

        assertEquals(2, hasher.partialCalls)
        assertEquals("different first 64 KB cannot be identical", 0, hasher.fullCalls)
    }

    @Test
    fun cancelledScanKeepsUnseenFilesVisible() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)

        coordinator().scan(sessionId)

        // Second pass over the same session, cancelled after the first file.
        var calls = 0
        val result = coordinator(cancelled = { calls++ >= 1 }).scan(sessionId)

        assertTrue(result.cancelled)
        val visible = fileRepo.getAllFilesBySession(sessionId).count { !it.isDeleted }
        assertEquals("files that were not reached are not missing", 2, visible)
    }

    @Test
    fun pausedScanStopsBeforeHashingTheNextFile() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)

        var paused = false
        val hasher = object : FileHasherWrapper {
            private val delegate = DefaultFileHasherWrapper
            override fun partialHash(file: File): String = delegate.partialHash(file)
            override fun fullHash(file: File): String = delegate.fullHash(file)
            override fun partialHash(file: File, isCancelled: () -> Boolean): String {
                // The user hit pause the moment hashing started.
                paused = true
                return delegate.partialHash(file, isCancelled)
            }

            override fun fullHash(file: File, isCancelled: () -> Boolean): String =
                delegate.fullHash(file, isCancelled)
        }

        val result = coordinator(hasher = hasher, cancelled = { paused }).scan(sessionId)

        assertTrue(result.cancelled)
        assertFalse(result.completed)
        // The pause happened before any hash was stored, not after the pass.
        assertTrue(fileRepo.getAllFilesBySession(sessionId).all { it.hashFull == null })
    }

    @Test
    fun rescanDoesNotRewriteCreatedAt() = runBlocking {
        write("DCIM/a.jpg", seed = 1)
        var now = 1_000L

        coordinator(clock = { now }).scan(sessionId)
        val first = fileRepo.getAllFilesBySession(sessionId).single()

        now = 2_000L
        coordinator(clock = { now }).scan(sessionId)
        val second = fileRepo.getAllFilesBySession(sessionId).single()

        assertEquals("the original creation time must survive a rescan", first.createdAt, second.createdAt)
        assertEquals(2_000L, second.updatedAt)
    }

    @Test
    fun hashingFailureDoesNotAbortTheScan() = runBlocking {
        val a = write("DCIM/a.jpg", seed = 1)
        write("DCIM/b.jpg", seed = 2)

        val flaky = object : FileHasherWrapper {
            private val delegate = DefaultFileHasherWrapper
            override fun partialHash(file: File): String {
                if (file.name == "a.jpg") error("simulated read failure")
                return delegate.partialHash(file)
            }
            override fun fullHash(file: File): String = delegate.fullHash(file)
        }

        val result = coordinator(hasher = flaky).scan(sessionId)

        assertTrue(result.completed)
        assertEquals(2, result.filesSeen)
        assertEquals(1, result.errors)
        assertTrue(a.exists())
        assertEquals(2, fileRepo.getAllFilesBySession(sessionId).size)
    }
}