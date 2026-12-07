package ir.jaroo.data.repo

import androidx.room.withTransaction
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.dao.TagDao
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.FileTagCrossRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FileRepository constructor(
    private val database: JarooDatabase
) {
    private val fileDao = database.fileDao()
    private val tagDao = database.tagDao()

    suspend fun insertFiles(files: List<ScannedFile>) = fileDao.insertAll(files)

    suspend fun insertFile(file: ScannedFile): Long = fileDao.insert(file)

    suspend fun updateFile(file: ScannedFile) = fileDao.update(file)

    suspend fun getFileById(id: Long): ScannedFile? = fileDao.getById(id)

    suspend fun getFileByPathAndSession(path: String, sessionId: Long): ScannedFile? =
        fileDao.getByPathAndSession(path, sessionId)

    fun getFilesBySession(sessionId: Long): Flow<List<ScannedFile>> =
        fileDao.getBySession(sessionId)

    suspend fun getAllFilesBySession(sessionId: Long): List<ScannedFile> =
        fileDao.getAllBySession(sessionId)

    suspend fun getPhotosBySession(sessionId: Long): List<ScannedFile> =
        fileDao.getPhotosBySession(sessionId)

    suspend fun filesByTag(tag: String, sessionId: Long): List<ScannedFile> =
        fileDao.filesByTag(tag, sessionId)

    suspend fun getFilesByHash(hash: String, sessionId: Long): List<ScannedFile> =
        fileDao.getByHash(hash, sessionId)

    suspend fun getFilesByPerceptualHash(phash: Long, sessionId: Long): List<ScannedFile> =
        fileDao.getByPerceptualHash(phash, sessionId)

    suspend fun getLargeFiles(sessionId: Long, minSize: Long): List<ScannedFile> =
        fileDao.getLargeFiles(sessionId, minSize)

    suspend fun getOldFiles(sessionId: Long, cutoff: Long): List<ScannedFile> =
        fileDao.getOldFiles(sessionId, cutoff)

    suspend fun getBlurryImages(sessionId: Long, threshold: Double): List<ScannedFile> =
        fileDao.getBlurryImages(sessionId, threshold)

    suspend fun getLargeVideos(sessionId: Long, minSize: Long): List<ScannedFile> =
        fileDao.getLargeVideos(sessionId, minSize)

    suspend fun getApkFiles(sessionId: Long): List<ScannedFile> =
        fileDao.getApkFiles(sessionId)

    suspend fun getOtherAppMedia(sessionId: Long): List<ScannedFile> =
        fileDao.getOtherAppMedia(sessionId)

    suspend fun countFilesBySession(sessionId: Long): Int = fileDao.countBySession(sessionId)

    suspend fun sumSizeBySession(sessionId: Long): Long = fileDao.sumSizeBySession(sessionId) ?: 0

    suspend fun markFileDeleted(id: Long, now: Long) = fileDao.markDeleted(id, now)

    suspend fun markAllFilesDeletedInSession(sessionId: Long, now: Long) = fileDao.markAllDeletedInSession(sessionId, now)

    // Tag operations
    suspend fun insertTags(tags: List<FileTag>) = tagDao.insertTags(tags)

    suspend fun insertTag(tag: FileTag) = tagDao.insertTag(tag)

    suspend fun insertCrossRefs(crossRefs: List<FileTagCrossRef>) = tagDao.insertCrossRefs(crossRefs)

    fun getTagsForFile(fileId: Long): Flow<List<FileTag>> = tagDao.getTagDetailsForFile(fileId)

    suspend fun getTagStatsForSession(sessionId: Long, tags: List<String>): List<TagDao.TagStats> =
        tagDao.getTagStatsForSession(sessionId, tags)

    suspend fun getAllTagCountsForSession(sessionId: Long): List<TagDao.TagCount> =
        tagDao.getAllTagCountsForSession(sessionId)

    suspend fun getTagStatsForSession(sessionId: Long): List<TagDao.TagStats> =
        tagDao.getAllTagStatsForSession(sessionId)

    suspend fun getUnionBytes(tags: List<String>, sessionId: Long): Long =
        tagDao.unionBytes(tags, sessionId) ?: 0

    private suspend fun replaceTagRefs(fileId: Long, tags: Set<String>) {
        tagDao.deleteCrossRefsForFile(fileId)
        if (tags.isNotEmpty()) tagDao.insertCrossRefs(tags.map { FileTagCrossRef(fileId, it) })
    }

    suspend fun setTagRefs(fileId: Long, tags: Set<String>) = replaceTagRefs(fileId, tags)

    /**
     * Writes the file row and its tags in one transaction. A crash can no longer
     * leave a file with half of its categories.
     */
    suspend fun saveFileWithTags(file: ScannedFile, tags: Set<String>): Long =
        database.withTransaction {
            val id = if (file.id == 0L) {
                fileDao.insert(file)
            } else {
                fileDao.update(file)
                file.id
            }
            replaceTagRefs(id, tags)
            id
        }

    /** Replaces every member of one tag without touching the other tags. */
    suspend fun replaceTagMembers(tag: String, fileIds: Set<Long>) {
        database.withTransaction {
            tagDao.deleteCrossRefsForTag(tag)
            if (fileIds.isNotEmpty()) {
                tagDao.insertCrossRefs(fileIds.map { FileTagCrossRef(it, tag) })
            }
        }
    }

    suspend fun requeryTagsForSession(sessionId: Long): Map<String, Int> {
        val counts = tagDao.getAllTagCountsForSession(sessionId)
        return counts.associate { it.tagName to it.count }
    }
}