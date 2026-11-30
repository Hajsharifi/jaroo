package ir.jaroo.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Downloads and stores LiteRT-LM model files with mandatory checksum
 * verification, resumable downloads, and tracking of installed models.
 */
class ModelManager(
    private val modelsDir: File,
    private val client: OkHttpClient = OkHttpClient(),
    private val wifiAvailable: () -> Boolean = { true }
) {

    fun modelFile(id: String): File {
        val catalogName = ModelCatalog.byId(id)?.effectiveFileName
        return File(modelsDir, catalogName ?: "$id.litertlm")
    }

    fun modelFile(info: ModelInfo): File = File(modelsDir, info.effectiveFileName)

    fun activeModelFile(id: String): File? = modelFile(id).takeIf { it.isFile && it.length() > 0 }

    fun isInstalled(id: String): Boolean = activeModelFile(id) != null

    fun delete(id: String): Boolean = modelFile(id).delete()

    /** Bytes already downloaded for [info], so the UI can show a resume point. */
    fun partialBytes(info: ModelInfo): Long {
        val part = partFile(info)
        return if (part.isFile) part.length() else 0L
    }

    private fun partFile(info: ModelInfo): File = File(modelsDir, "${info.id}.part")

    /**
     * Streams the model into a `.part` file, resuming with a Range request when
     * a previous attempt left one, verifies SHA-256 over the whole file and only
     * then renames it into place.
     *
     * Network failures keep the `.part` file so the next attempt resumes; a
     * checksum mismatch deletes it because the bytes are unusable.
     */
    fun download(info: ModelInfo): Flow<DownloadState> = flow {
        if (!info.enabled) {
            emit(DownloadState.Failed("دانلود این مدل در این نسخه فعال نیست."))
            return@flow
        }
        if (!wifiAvailable()) {
            emit(DownloadState.Failed("دانلود مدل فقط روی وای‌فای مجاز است."))
            return@flow
        }
        if (info.url.isBlank() || info.sha256.isBlank() || info.sizeBytes <= 0L) {
            emit(DownloadState.Failed("اطلاعات مدل کامل نیست."))
            return@flow
        }

        modelsDir.mkdirs()
        val temp = partFile(info)
        val target = modelFile(info)

        var existing = temp.length().coerceAtLeast(0L)
        if (existing >= info.sizeBytes) {
            temp.delete()
            existing = 0L
        }

        val builder = Request.Builder().url(info.url)
        if (existing > 0L) builder.header("Range", "bytes=$existing-")

        val response = try {
            client.newCall(builder.build()).execute()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            emit(DownloadState.Failed(t.message ?: "خطای شبکه در دانلود"))
            return@flow
        }

        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            emit(DownloadState.Failed("دانلود ناموفق (کد $code)"))
            return@flow
        }

        val body = response.body
        if (body == null) {
            response.close()
            emit(DownloadState.Failed("پاسخ خالی بود"))
            return@flow
        }

        // A server that ignores Range returns 200 with the whole body; start over.
        val append = existing > 0L && response.code == 206
        if (existing > 0L && !append) existing = 0L

        var read = existing
        var lastEmit = read

        try {
            java.io.FileOutputStream(temp, append).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (read - lastEmit >= 512 * 1024) {
                            lastEmit = read
                            emit(DownloadState.Progress(read, info.sizeBytes))
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            emit(DownloadState.Failed(t.message ?: "دانلود قطع شد؛ دوباره تلاش کن."))
            return@flow
        } finally {
            response.close()
        }

        if (read != info.sizeBytes) {
            emit(DownloadState.Failed("فایل ناقص است؛ دوباره دانلود کن."))
            return@flow
        }

        if (!sha256Of(temp).equals(info.sha256, ignoreCase = true)) {
            temp.delete()
            emit(DownloadState.Failed("checksum مطابقت ندارد؛ فایل ناقص پاک شد."))
            return@flow
        }

        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            emit(DownloadState.Failed("ذخیرهٔ فایل مدل ممکن نشد."))
            return@flow
        }

        emit(DownloadState.Progress(read, read))
        emit(DownloadState.Completed(target))
    }.flowOn(Dispatchers.IO)

    /** Copies a user-picked model file into the models directory. */
    fun importStream(id: String, input: InputStream): File {
        modelsDir.mkdirs()
        val target = modelFile(id)
        val temp = File(modelsDir, "$id.importing")
        temp.delete()
        input.use { source ->
            temp.outputStream().use { out -> source.copyTo(out) }
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IllegalStateException("could not store imported model")
        }
        return target
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) sb.append(((b.toInt() and 0xFF) + 0x100).toString(16).substring(1))
        return sb.toString()
    }
}
