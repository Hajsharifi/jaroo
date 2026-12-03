package ir.jaroo.photo

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/**
 * Small OCR-specific image helpers: grayscale + contrast, and overlapping
 * tiles so small text is not lost when the vision encoder downsizes.
 */
object OcrImagePreprocessor {

    fun preprocess(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val out = IntArray(pixels.size)
        for (index in pixels.indices) {
            val color = pixels[index]
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            val gray = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
            val contrasted = ((gray - 128) * 1.35 + 128).toInt().coerceIn(0, 255)
            out[index] = (0xFF shl 24) or (contrasted shl 16) or
                (contrasted shl 8) or contrasted
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(out, 0, width, 0, 0, width, height)
        return bitmap
    }

    fun tiles(bitmap: Bitmap, rows: Int, cols: Int, overlap: Float = 0.1f): List<Bitmap> {
        val safeRows = rows.coerceAtLeast(1)
        val safeCols = cols.coerceAtLeast(1)
        val tileWidth = (bitmap.width / safeCols.toFloat()).toInt()
        val tileHeight = (bitmap.height / safeRows.toFloat()).toInt()
        if (tileWidth <= 0 || tileHeight <= 0) return listOf(bitmap)

        val overlapWidth = (tileWidth * overlap.coerceIn(0f, 0.4f)).toInt()
        val overlapHeight = (tileHeight * overlap.coerceIn(0f, 0.4f)).toInt()
        val result = mutableListOf<Bitmap>()

        for (row in 0 until safeRows) {
            for (col in 0 until safeCols) {
                val x = (col * tileWidth - overlapWidth).coerceAtLeast(0)
                val y = (row * tileHeight - overlapHeight).coerceAtLeast(0)
                val width = (tileWidth + 2 * overlapWidth)
                    .coerceAtMost(bitmap.width - x)
                val height = (tileHeight + 2 * overlapHeight)
                    .coerceAtMost(bitmap.height - y)
                if (width > 0 && height > 0) {
                    result += Bitmap.createBitmap(bitmap, x, y, width, height)
                }
            }
        }
        return result.ifEmpty { listOf(bitmap) }
    }

    fun toJpeg(bitmap: Bitmap, quality: Int = 95): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
