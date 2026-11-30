package ir.jaroo.scan.metadata

import android.media.MediaMetadataRetriever
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads metadata directly from the file using [MediaMetadataRetriever].
 * Works for audio/video; for images width/height come from the retriever too
 * when available. Returns null if the file cannot be read.
 */
class AndroidMediaMetadataReader : MediaMetadataReader {

    override suspend fun read(path: String): FileMeta? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.isFile) return@withContext null

        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase())

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            FileMeta(width = width, height = height, durationMs = duration, mimeType = mime)
        } catch (t: Throwable) {
            FileMeta(mimeType = mime)
        } finally {
            runCatching { retriever.release() }
        }
    }
}