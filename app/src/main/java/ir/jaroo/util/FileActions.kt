package ir.jaroo.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Small, dependency-free file actions: hand a file to another app, or pack a
 * selection into a zip. Nothing here deletes or moves the originals.
 */
object FileActions {

    fun shareIntent(
        context: Context,
        file: File,
        mimeType: String?,
        stripLocation: Boolean = false
    ): Intent? =
        runCatching {
            val target = if (stripLocation) stripLocation(context, file) ?: file else file
            val uri = uriFor(context, target)
            Intent(Intent.ACTION_SEND)
                .setType(mimeType?.takeIf { it.isNotBlank() } ?: "*/*")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.getOrNull()

    /**
     * Copies [file] into the cache and removes its GPS tags, so a shared photo
     * does not reveal where it was taken. Returns null when the format cannot
     * be edited, and the caller falls back to the original file.
     */
    fun stripLocation(context: Context, file: File): File? = runCatching {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val copy = File(dir, file.name)
        file.copyTo(copy, overwrite = true)
        val exif = android.media.ExifInterface(copy.absolutePath)
        GPS_TAGS.forEach { tag -> exif.setAttribute(tag, null) }
        exif.saveAttributes()
        copy
    }.getOrNull()

    private val GPS_TAGS = listOf(
        android.media.ExifInterface.TAG_GPS_LATITUDE,
        android.media.ExifInterface.TAG_GPS_LATITUDE_REF,
        android.media.ExifInterface.TAG_GPS_LONGITUDE,
        android.media.ExifInterface.TAG_GPS_LONGITUDE_REF,
        android.media.ExifInterface.TAG_GPS_ALTITUDE,
        android.media.ExifInterface.TAG_GPS_ALTITUDE_REF,
        android.media.ExifInterface.TAG_GPS_TIMESTAMP,
        android.media.ExifInterface.TAG_GPS_DATESTAMP,
        android.media.ExifInterface.TAG_GPS_PROCESSING_METHOD
    )

    fun shareManyIntent(context: Context, files: List<File>, mimeType: String?): Intent? {
        if (files.isEmpty()) return null
        return runCatching {
            val uris = ArrayList<Uri>(files.size)
            files.forEach { uris += uriFor(context, it) }
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType(mimeType?.takeIf { it.isNotBlank() } ?: "*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.getOrNull()
    }

    fun openIntent(context: Context, file: File, mimeType: String?): Intent? =
        runCatching {
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uriFor(context, file), mimeType?.takeIf { it.isNotBlank() } ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.getOrNull()

    /** A stable, human-readable name for a zip of [files]. */
    fun zipName(files: List<File>, nowMs: Long = System.currentTimeMillis()): String {
        val base = files.firstOrNull()?.nameWithoutExtension
            ?.takeIf { it.isNotBlank() }
            ?: "jaroo"
        val suffix = if (files.size > 1) "-${files.size}" else ""
        return "$base$suffix-$nowMs.zip"
    }

    /**
     * Writes [files] into [destination] as a zip. Duplicate entry names get a
     * numeric prefix so no member is silently dropped. Returns false on any
     * failure and removes the partial archive.
     */
    fun zip(files: List<File>, destination: File): Boolean {
        if (files.isEmpty()) return false
        // Check before creating the archive so a missing member cannot leave an
        // empty zip behind.
        if (files.any { !it.isFile }) return false
        destination.parentFile?.mkdirs()
        return try {
            ZipOutputStream(BufferedOutputStream(destination.outputStream())).use { out ->
                val used = mutableSetOf<String>()
                files.forEachIndexed { index, file ->
                    val entryName = uniqueEntryName(file.name, index, used)
                    out.putNextEntry(ZipEntry(entryName))
                    BufferedInputStream(file.inputStream()).use { input ->
                        input.copyTo(out)
                    }
                    out.closeEntry()
                }
            }
            true
        } catch (t: Throwable) {
            runCatching { destination.delete() }
            false
        }
    }

    private fun uniqueEntryName(name: String, index: Int, used: MutableSet<String>): String {
        val candidate = name.ifBlank { "file-$index" }
        if (used.add(candidate)) return candidate
        var n = 1
        while (true) {
            val next = "$n-$candidate"
            if (used.add(next)) return next
            n++
        }
    }

    private fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
