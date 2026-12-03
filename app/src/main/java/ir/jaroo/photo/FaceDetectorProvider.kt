package ir.jaroo.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PointF
import android.media.FaceDetector
import java.io.ByteArrayOutputStream

data class DetectedFace(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val cropJpeg: ByteArray
)

/** Detects frontal faces and returns a padded JPEG crop for each one. */
interface FaceDetectorProvider {
    fun detect(path: String): List<DetectedFace>
}

class AndroidFaceDetectorProvider(
    private val maxFaces: Int = 8,
    private val maxSide: Int = 512
) : FaceDetectorProvider {

    override fun detect(path: String): List<DetectedFace> = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return emptyList()

        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return emptyList()

        val bitmap = if (decoded.config == Bitmap.Config.RGB_565) {
            decoded
        } else {
            decoded.copy(Bitmap.Config.RGB_565, false) ?: decoded
        }
        if (bitmap !== decoded) decoded.recycle()

        val detector = FaceDetector(bitmap.width, bitmap.height, maxFaces)
        val faces = arrayOfNulls<FaceDetector.Face>(maxFaces)
        val count = detector.findFaces(bitmap, faces)
        val result = mutableListOf<DetectedFace>()

        for (i in 0 until count) {
            val face = faces[i] ?: continue
            val mid = PointF()
            face.getMidPoint(mid)
            val eye = face.eyesDistance()
            val width = (eye * 2.5f).toInt().coerceAtLeast(16)
            val height = (width * 1.3f).toInt().coerceAtLeast(16)
            val x = (mid.x - width / 2f).toInt().coerceIn(0, bitmap.width - 1)
            val y = (mid.y - height / 2f).toInt().coerceIn(0, bitmap.height - 1)
            val cropWidth = width.coerceAtMost(bitmap.width - x)
            val cropHeight = height.coerceAtMost(bitmap.height - y)
            if (cropWidth < 16 || cropHeight < 16) continue

            val crop = Bitmap.createBitmap(bitmap, x, y, cropWidth, cropHeight)
            val out = ByteArrayOutputStream()
            crop.compress(Bitmap.CompressFormat.JPEG, 85, out)
            crop.recycle()
            result += DetectedFace(x, y, cropWidth, cropHeight, out.toByteArray())
        }
        bitmap.recycle()
        result
    }.getOrDefault(emptyList())
}
