package ir.jaroo.photo

import android.graphics.BitmapFactory
import android.media.ExifInterface
import ir.jaroo.data.db.entity.ScannedFile

data class PhotoInsights(
    val dominantColors: List<Int> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: PhotoSource = PhotoSource.OTHER,
    val qualityScore: Int = 0,
    val cameraMake: String? = null
)

/** Reads the cheap per-photo facts used by colour/location/source filters. */
interface PhotoInsightsExtractor {
    fun extract(file: ScannedFile): PhotoInsights
}

class AndroidPhotoInsightsExtractor(
    private val maxSide: Int = 64
) : PhotoInsightsExtractor {

    override fun extract(file: ScannedFile): PhotoInsights {
        val exif = runCatching { ExifInterface(file.path) }.getOrNull()
        val latLong = FloatArray(2)
        val hasLocation = runCatching { exif?.getLatLong(latLong) == true }.getOrDefault(false)
        val make = runCatching { exif?.getAttribute(ExifInterface.TAG_MAKE) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val colors = runCatching { dominantColors(file.path) }.getOrDefault(emptyList())
        val source = PhotoSourceClassifier.classify(file.path, file.name, make)
        val quality = PhotoQuality.score(
            blurScore = file.blurScore,
            width = file.width,
            height = file.height,
            sizeBytes = file.sizeBytes
        )
        return PhotoInsights(
            dominantColors = colors,
            latitude = if (hasLocation) latLong[0].toDouble() else null,
            longitude = if (hasLocation) latLong[1].toDouble() else null,
            source = source,
            qualityScore = quality,
            cameraMake = make
        )
    }

    private fun dominantColors(path: String): List<Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return emptyList()

        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return emptyList()

        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            DominantColors.fromPixels(pixels)
        } finally {
            bitmap.recycle()
        }
    }
}
