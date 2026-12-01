package ir.jaroo.search

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import ir.jaroo.util.ImageUtil
import java.io.ByteArrayOutputStream
import java.io.File

/** Grabs one representative frame from a video for the embedding model. */
object VideoSampler {

    fun frameJpeg(path: String, atMs: Long = 1_000L): ByteArray? = runCatching {
        val file = File(path)
        if (!file.isFile || file.length() == 0L) return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            val frame: Bitmap? = retriever.getFrameAtTime(
                atMs * 1000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.frameAtTime
            if (frame == null) return null
            val out = ByteArrayOutputStream()
            frame.compress(Bitmap.CompressFormat.JPEG, 88, out)
            frame.recycle()
            ImageUtil.downscale(out.toByteArray())
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}
