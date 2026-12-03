package ir.jaroo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Prepares a picked photo for the local model. On-device vision encoders want a
 * modest resolution; an untouched 12 MP photo would only cost memory and time.
 */
object ImageUtil {

    const val MAX_SIDE = 1024
    const val OCR_MAX_SIDE = 2048
    private const val QUALITY = 85

    fun fromUri(context: Context, uri: Uri): ByteArray? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        downscale(raw)
    }.getOrNull()

    /** OCR needs more pixels than a thumbnail; small text disappears at 1024. */
    fun forOcr(context: Context, uri: Uri): ByteArray? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        downscale(raw, maxSide = OCR_MAX_SIDE, quality = 95)
    }.getOrNull()

    /** Same downscale, but reads the original from disk (used by the indexer). */
    fun downscaleFile(
        path: String,
        maxSide: Int = MAX_SIDE,
        quality: Int = QUALITY
    ): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }

        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bitmap.recycle()
        out.toByteArray()
    }.getOrNull()

    fun downscale(
        bytes: ByteArray,
        maxSide: Int = MAX_SIDE,
        quality: Int = QUALITY
    ): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }

        val bitmap = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bitmap.recycle()
        out.toByteArray()
    }.getOrNull()
}
