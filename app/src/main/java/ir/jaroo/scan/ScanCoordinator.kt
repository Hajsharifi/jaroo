package ir.jaroo.scan

import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.scan.detect.DefaultFileHasherWrapper
import ir.jaroo.scan.hash.HashCancelledException
import kotlin.coroutines.cancellation.CancellationException
import ir.jaroo.scan.detect.ExactDuplicateDetector
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.scan.detect.FileHasherWrapper
import ir.jaroo.scan.detect.HeuristicTaggers
import ir.jaroo.scan.detect.ImageHashProvider
import ir.jaroo.scan.detect.AndroidBlurScoreProvider
import ir.jaroo.scan.detect.AndroidImageHashProvider
import ir.jaroo.scan.detect.BlurScoreProvider
import ir.jaroo.scan.detect.NearDuplicateDetector
import ir.jaroo.scan.detect.TagConfig
import ir.jaroo.scan.metadata.FileMeta
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.scan.metadata.MediaMetadataReader
import java.io.File

/**
 * Orchestrates a full scan: count, enrich, hash, deduplicate, tag, persist.
 *
 * The scan is split into phases with fixed weights so the UI can show an honest
 * percentage instead of a raw file counter. Results are written incrementally,
 * so cancelling keeps everything found so far. Re-running with the same session
 * reuses hashes for files whose path+size+mtime did not change.
 *
 * Cancellation is only polled from the metadata phase onward: the counting pass
 * is short, bounded, and has to walk the tree once to learn the total, so
 * interrupting it would leave the percentage without a denominator.
 */
class ScanCoordinator(
    private val enumerator: FileEnumerator,
    private val config: ScanConfig,
    private val tagConfig: TagConfig,
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val metadataReader: MediaMetadataReader,
    private val hasher: FileHasherWrapper = DefaultFileHasherWrapper,
    private val imageHashes: ImageHashProvider = AndroidImageHashProvider,
    private val blurScorer: BlurScoreProvider = AndroidBlurScoreProvider,
    private val emptyFolderRepository: EmptyFolderRepository? = null,
    private val apkInspector: ApkInspector? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val isCancelled: () -> Boolean = { false },
    private val progressEvery: Int = 25
) {

    suspend fun scan(
        sessionId: Long,
        previousFiles: Map<String, ScannedFile> = emptyMap(),
        estimatedTotalFiles: () -> Int = { 0 },
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanResult {
        seedCategories()
        val existing = fileRepository
            .getAllFilesBySession(sessionId)
            .associateBy { it.path }

        var errors = 0
        var cancelled = false

        val estimate = runCatching { estimatedTotalFiles() }.getOrDefault(0).coerceAtLeast(0)
        val totalFiles = countFiles(estimate, onProgress)

        val collected = mutableListOf<EnrichedFile>()
        val seenPaths = mutableSetOf<String>()
        var filesSeen = 0
        var bytesScanned = 0L

        val metadataStartedAt = clock()
        for (raw in enumerator.enumerate()) {
            if (isCancelled()) {
                cancelled = true
                break
            }

            seenPaths += raw.path
            val stored = existing[raw.path]
            // A completed previous session is a hash source, not a row to update:
            // the new session must get its own rows.
            val reference = stored ?: previousFiles[raw.path]
            val unchanged = reference != null &&
                reference.sizeBytes == raw.sizeBytes &&
                reference.lastModifiedEpochMs == raw.lastModifiedEpochMs

            val meta = try {
                if (unchanged) reference?.toFileMeta() else readMetadata(raw)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                errors++
                null
            }

            collected += EnrichedFile(
                raw = raw,
                meta = meta,
                id = stored?.id,
                unchanged = unchanged,
                blurScore = reference?.blurScore,
                createdAt = reference?.createdAt
            )

            filesSeen++
            bytesScanned += raw.sizeBytes
            if (shouldReport(filesSeen)) {
                val rate = ScanProgressCalculator.rate(filesSeen, clock() - metadataStartedAt)
                onProgress(
                    ScanProgressCalculator.at(
                        phase = ScanPhase.METADATA,
                        fraction = fractionOf(filesSeen, totalFiles),
                        filesSeen = filesSeen,
                        totalFiles = totalFiles,
                        bytesScanned = bytesScanned,
                        currentPath = raw.path,
                        etaSeconds = ScanProgressCalculator.etaSeconds(totalFiles - filesSeen, rate)
                    )
                )
            }
        }

        val hashed = try {
            hashCollected(
                collected = collected,
                existing = existing,
                previousFiles = previousFiles,
                totalFiles = totalFiles,
                filesSeen = filesSeen,
                bytesScanned = bytesScanned,
                onError = { errors++ },
                onProgress = { snapshot -> onProgress(snapshot) }
            )
        } catch (e: HashCancelledException) {
            // Stopped mid-file by a pause or cancel; keep what was read so far.
            cancelled = true
            collected
        }

        onProgress(
            ScanProgressCalculator.at(
                ScanPhase.DUPLICATES, 0f, filesSeen, totalFiles, bytesScanned, null
            )
        )

        val hashable = hashed.filter { it.hashFull != null && it.hashPrefix != null }
        val duplicates = try {
            ExactDuplicateDetector(hasher).findWithHashes(
                files = hashable.map { it.raw },
                fullHashes = hashable.associate { it.raw.path to it.hashFull!! },
                minSizeBytes = config.minFileSizeBytes
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            errors++
            emptyList()
        }

        val duplicatePaths = duplicates.flatMap { it.files }.map { it.path }.toSet()

        val nearDuplicatePaths = try {
            val hashes = hashed
                .filter { it.meta?.mimeType?.startsWith("image/") == true }
                .mapNotNull { item -> item.perceptualHash?.let { item.raw.path to it } }
                .toMap()
            NearDuplicateDetector.group(hashes)
                .flatMap { it }
                .toSet()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            errors++
            emptySet()
        }

        onProgress(
            ScanProgressCalculator.at(
                ScanPhase.DUPLICATES, 1f, filesSeen, totalFiles, bytesScanned, null
            )
        )

        val tagStartedAt = clock()
        val installedPackages = runCatching { apkInspector?.installedPackages() }
            .getOrNull()
            .orEmpty()
        hashed.forEachIndexed { index, item ->
            persist(
                item = item,
                isDuplicate = item.raw.path in duplicatePaths,
                isNearDuplicate = item.raw.path in nearDuplicatePaths,
                sessionId = sessionId,
                installedPackages = installedPackages,
                apkPackageResolver = { path ->
                    runCatching { apkInspector?.packageName(path) }.getOrNull()
                }
            )
            val done = index + 1
            if (shouldReport(done)) {
                val rate = ScanProgressCalculator.rate(done, clock() - tagStartedAt)
                onProgress(
                    ScanProgressCalculator.at(
                        phase = ScanPhase.TAGGING,
                        fraction = fractionOf(done, hashed.size),
                        filesSeen = filesSeen,
                        totalFiles = totalFiles,
                        bytesScanned = bytesScanned,
                        currentPath = item.raw.path,
                        etaSeconds = ScanProgressCalculator.etaSeconds(hashed.size - done, rate)
                    )
                )
            }
        }

        // Mark files that no longer exist on disk. Never on a cancelled or
        // paused pass: the files it did not reach are not missing.
        if (isCancelled()) cancelled = true

        if (!cancelled) {
            val missingIds = existing.filterKeys { it !in seenPaths }.values.map { it.id }
            missingIds.forEach { fileRepository.markFileDeleted(it, clock()) }
        }

        if (!cancelled) {
            runCatching {
                emptyFolderRepository?.replaceForSession(
                    sessionId = sessionId,
                    paths = enumerator.emptyDirectories().map { it.absolutePath }
                )
            }
        }

        // Replace duplicate groups for this session.
        scanRepository.deleteDuplicateGroupsBySession(sessionId)
        val groups = duplicates.mapNotNull { group ->
            val representative = fileRepository.getFileByPathAndSession(
                group.files.first().path, sessionId
            ) ?: return@mapNotNull null
            DuplicateGroup(
                hashFull = group.hashFull,
                fileCount = group.files.size,
                totalSizeBytes = group.totalSizeBytes,
                representativeFileId = representative.id,
                scanSessionId = sessionId
            )
        }
        if (groups.isNotEmpty()) scanRepository.insertDuplicateGroups(groups)

        val completed = !cancelled
        scanRepository.updateSessionProgress(
            id = sessionId,
            completedAt = if (completed) clock() else null,
            filesSeen = filesSeen,
            bytesScanned = bytesScanned,
            completed = completed,
            cancelled = cancelled,
            error = null
        )

        onProgress(
            ScanProgressCalculator.at(
                ScanPhase.FINISHING, 1f, filesSeen, totalFiles, bytesScanned, null
            )
        )

        return ScanResult(
            completed = completed,
            cancelled = cancelled,
            filesSeen = filesSeen,
            bytesScanned = bytesScanned,
            errors = errors
        )
    }

    /** First pass: learn the exact number of candidate files. */
    private fun countFiles(estimate: Int, onProgress: (ScanProgress) -> Unit): Int {
        var counted = 0
        for (_raw in enumerator.enumerate()) {
            counted++
            if (counted % COUNT_PROGRESS_EVERY == 0) {
                onProgress(
                    ScanProgressCalculator.at(
                        phase = ScanPhase.COUNTING,
                        fraction = if (estimate > 0) counted.toFloat() / estimate else 0f,
                        filesSeen = counted,
                        totalFiles = 0,
                        bytesScanned = 0L,
                        currentPath = null
                    )
                )
            }
        }
        onProgress(
            ScanProgressCalculator.at(ScanPhase.COUNTING, 1f, counted, counted, 0L, null)
        )
        return counted
    }

    /**
     * Second pass: fingerprint the collected files.
     *
     * Two cheap observations keep this fast on a real gallery:
     * - exact duplicates must have the same byte size, so files with a unique
     *   size are never opened at all (this used to read every video to the end);
     * - the full SHA-256 is only needed when the first 64 KB already collide.
     *
     * Unchanged files reuse their stored hashes, and an image whose perceptual
     * hash is missing gets it computed once (a backfill).
     */
    private suspend fun hashCollected(
        collected: List<EnrichedFile>,
        existing: Map<String, ScannedFile>,
        previousFiles: Map<String, ScannedFile>,
        totalFiles: Int,
        filesSeen: Int,
        bytesScanned: Long,
        onError: () -> Unit,
        onProgress: (ScanProgress) -> Unit
    ): List<EnrichedFile> {
        if (collected.isEmpty()) return collected

        val sharedSizes = collected
            .groupBy { it.raw.sizeBytes }
            .filterValues { it.size > 1 }
            .keys

        // Phase one can never need more than one report per file; using that as
        // the denominator keeps the bar monotonic when phase two turns out small.
        val upperBound = collected.size * 2
        var done = 0

        fun report(path: String) {
            onProgress(
                ScanProgressCalculator.at(
                    phase = ScanPhase.HASHING,
                    fraction = done.toFloat() / upperBound.coerceAtLeast(1),
                    filesSeen = filesSeen,
                    totalFiles = totalFiles,
                    bytesScanned = bytesScanned,
                    currentPath = path
                )
            )
        }

        val partials = ArrayList<EnrichedFile>(collected.size)
        for (item in collected) {
            if (isCancelled()) throw HashCancelledException()
            val stored = existing[item.raw.path] ?: previousFiles[item.raw.path]
            val isImage = item.meta?.mimeType?.startsWith("image/") == true

            var hashed = item
            if (item.raw.sizeBytes in sharedSizes) {
                val reusable = item.unchanged && stored?.hashFull != null && stored.hashPrefix != null
                hashed = if (reusable) {
                    item.copy(hashFull = stored?.hashFull, hashPrefix = stored?.hashPrefix)
                } else {
                    try {
                        item.copy(hashPrefix = hasher.partialHash(File(item.raw.path), isCancelled))
                    } catch (e: HashCancelledException) {
                        throw e
                    } catch (t: Throwable) {
                        if (t is CancellationException) throw t
                        onError()
                        item
                    }
                }
            }

            hashed = withPerceptualHash(hashed, stored, isImage, onError)
            hashed = withBlurScore(hashed, stored, isImage, onError)
            partials += hashed
            done++
            if (shouldReport(done)) report(hashed.raw.path)
        }

        // Group every file that has a prefix, including files whose full hash
        // was reused from a previous scan. A new copy must be compared against
        // those stored hashes, not left alone in its own group.
        val fullNeeded = partials
            .filter { it.hashPrefix != null }
            .groupBy { it.raw.sizeBytes to it.hashPrefix }
            .values
            .filter { group -> group.size > 1 && group.any { it.hashFull == null } }
            .flatten()
            .filter { it.hashFull == null }

        val totalWork = collected.size + fullNeeded.size
        var exact = collected.size
        val fullHashes = HashMap<String, String>(fullNeeded.size)
        for (item in fullNeeded) {
            if (isCancelled()) throw HashCancelledException()
            try {
                fullHashes[item.raw.path] = hasher.fullHash(File(item.raw.path), isCancelled)
            } catch (e: HashCancelledException) {
                throw e
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                onError()
            }
            exact++
            onProgress(
                ScanProgressCalculator.at(
                    phase = ScanPhase.HASHING,
                    fraction = exact.toFloat() / totalWork.coerceAtLeast(1),
                    filesSeen = filesSeen,
                    totalFiles = totalFiles,
                    bytesScanned = bytesScanned,
                    currentPath = item.raw.path
                )
            )
        }

        return partials.map { item ->
            val full = fullHashes[item.raw.path]
            if (full == null) item else item.copy(hashFull = full)
        }
    }

    /** Images get a dHash for near-duplicate detection; other files never do. */
    private fun withPerceptualHash(
        item: EnrichedFile,
        stored: ScannedFile?,
        isImage: Boolean,
        onError: () -> Unit
    ): EnrichedFile {
        if (!isImage) return item.copy(perceptualHash = null)
        if (item.unchanged && stored?.perceptualHash != null) {
            return item.copy(perceptualHash = stored.perceptualHash)
        }
        return try {
            item.copy(perceptualHash = imageHashes.perceptualHash(item.raw.path))
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onError()
            item
        }
    }

    /**
     * Camera photos get a sharpness score so the BLURRY category is real. The
     * score is reused for unchanged files and skipped for screenshots/downloads,
     * where the tagger would ignore it anyway.
     */
    private fun withBlurScore(
        item: EnrichedFile,
        stored: ScannedFile?,
        isImage: Boolean,
        onError: () -> Unit
    ): EnrichedFile {
        if (!isImage) return item.copy(blurScore = null)
        val meta = item.meta
        val cameraPhoto = HeuristicTaggers.isCameraPhoto(
            item.raw.path.lowercase(),
            item.raw.name.lowercase(),
            meta
        )
        if (!cameraPhoto) return item.copy(blurScore = null)
        if (item.unchanged && stored?.blurScore != null) {
            return item.copy(blurScore = stored.blurScore)
        }
        return try {
            item.copy(blurScore = blurScorer.score(item.raw.path))
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onError()
            item
        }
    }

    private suspend fun persist(
        item: EnrichedFile,
        isDuplicate: Boolean,
        isNearDuplicate: Boolean,
        sessionId: Long,
        installedPackages: Set<String>,
        apkPackageResolver: (String) -> String?
    ) {
        val tags = HeuristicTaggers.tagsFor(
            file = item.raw,
            meta = item.meta,
            nowMs = clock(),
            config = tagConfig,
            installedPackages = installedPackages,
            blurScore = item.blurScore,
            apkPackageResolver = apkPackageResolver
        ).toMutableSet()

        if (isDuplicate) tags += FileCategory.DUPLICATE_EXACT
        if (isNearDuplicate) tags += FileCategory.DUPLICATE_NEAR

        // An APK waiting to be installed is not "already installed"; only tag it
        // when the installed app is at least as new as the file.
        if (FileCategory.INSTALLED_APK in tags &&
            apkInspector?.isInstalledAndCurrent(item.raw.path) == false
        ) {
            tags -= FileCategory.INSTALLED_APK
        }

        val entity = ScannedFile(
            id = item.id ?: 0,
            path = item.raw.path,
            name = item.raw.name,
            sizeBytes = item.raw.sizeBytes,
            lastModifiedEpochMs = item.raw.lastModifiedEpochMs,
            mimeType = item.meta?.mimeType,
            kind = FileKinds.of(item.raw.name, item.meta?.mimeType).name,
            width = item.meta?.width,
            height = item.meta?.height,
            durationMs = item.meta?.durationMs,
            hashPrefix = item.hashPrefix,
            hashFull = item.hashFull,
            perceptualHash = item.perceptualHash,
            blurScore = item.blurScore,
            scanSessionId = sessionId,
            createdAt = item.createdAt ?: clock(),
            updatedAt = clock()
        )

        val fileId = if (item.id == null) {
            fileRepository.insertFile(entity)
        } else {
            fileRepository.updateFile(entity)
            item.id
        }

        fileRepository.setTagRefs(fileId, tags.map { it.name }.toSet())
    }

    private fun shouldReport(done: Int): Boolean = progressEvery <= 0 || done % progressEvery == 0

    private fun fractionOf(done: Int, total: Int): Float =
        if (total > 0) done.toFloat() / total else 0f

    private suspend fun seedCategories() {
        val tags = FileCategory.values().map { category ->
            FileTag(
                name = category.name,
                displayName = category.name,
                priority = if (category == FileCategory.DUPLICATE_EXACT) 100 else 0,
                isWarning = category == FileCategory.OTHER_APP_MEDIA
            )
        }
        fileRepository.insertTags(tags)
    }

    private suspend fun readMetadata(raw: RawFile): FileMeta? {
        val ext = raw.name.substringAfterLast('.', "").lowercase()
        if (ext !in MEDIA_EXTENSIONS) return FileMeta(mimeType = mimeFor(ext))
        return runCatching { metadataReader.read(raw.path) }.getOrNull()
            ?: FileMeta(mimeType = mimeFor(ext))
    }

    private fun mimeFor(ext: String): String? = when (ext) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "heic", "heif" -> "image/heic"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "tif", "tiff" -> "image/tiff"
        "avif" -> "image/avif"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "3gp" -> "video/3gpp"
        "m4v" -> "video/x-m4v"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/x-wav"
        "flac" -> "audio/flac"
        "ogg" -> "audio/ogg"
        "opus" -> "audio/opus"
        "amr" -> "audio/amr"
        "wma" -> "audio/x-ms-wma"
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "txt" -> "text/plain"
        "csv" -> "text/csv"
        "md" -> "text/markdown"
        "epub" -> "application/epub+zip"
        "html", "htm" -> "text/html"
        "xml" -> "application/xml"
        "json" -> "application/json"
        "rar" -> "application/x-rar-compressed"
        "7z" -> "application/x-7z-compressed"
        "tar" -> "application/x-tar"
        "gz" -> "application/gzip"
        "bz2" -> "application/x-bzip2"
        "xz" -> "application/x-xz"
        "iso" -> "application/x-iso9660-image"
        "jar" -> "application/java-archive"
        "apk" -> "application/vnd.android.package-archive"
        "apks", "xapk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        else -> null
    }

    private fun ScannedFile.toFileMeta() = FileMeta(
        width = width,
        height = height,
        durationMs = durationMs,
        mimeType = mimeType
    )

    private data class EnrichedFile(
        val raw: RawFile,
        val meta: FileMeta?,
        val id: Long?,
        val unchanged: Boolean,
        val hashFull: String? = null,
        val hashPrefix: String? = null,
        val perceptualHash: Long? = null,
        /** Carried through so a rescan does not erase computed metadata. */
        val blurScore: Double? = null,
        val createdAt: Long? = null
    )

    companion object {
        private const val COUNT_PROGRESS_EVERY = 250

        private val MEDIA_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "gif",
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v",
            "mp3", "m4a", "wav", "flac"
        )
    }
}
