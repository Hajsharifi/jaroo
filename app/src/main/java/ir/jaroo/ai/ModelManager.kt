package ir.jaroo.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Downloads and stores LiteRT-LM model files with mandatory checksum
 * verification, resumable downloads, and tracking of installed models.
 *
 * Downloads of the same model are serialised: a second tap while one is running
 * waits instead of writing to the same `.part` file, and finds the finished
 * file without downloading it again.
 */
class ModelManager(
    private val modelsDir: File,
    private val client: OkHttpClient = OkHttpClient(),
    private val wifiAvailable: () -> Boolean = { true }
) {

    private val downloadLocks = ConcurrentHashMap<String, Mutex>()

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

        if (isComplete(target, info)) {
            emit(DownloadState.Progress(info.sizeBytes, info.sizeBytes))
            emit(DownloadState.Completed(target))
            return@flow
        }

        downloadLocks.getOrPut(info.id) { Mutex() }.withLock {
            // A parallel collector may have finished while we waited for the lock.
            if (isComplete(target, info)) {
                emit(DownloadState.Progress(info.sizeBytes, info.sizeBytes))
                emit(DownloadState.Completed(target))
                return@withLock
            }
            transfer(info, temp, target)
        }
    }.flowOn(Dispatchers.IO)

    private fun isComplete(target: File, info: ModelInfo): Boolean =
        target.isFile && target.length() == info.sizeBytes

    private suspend fun FlowCollector<DownloadState>.transfer(
        info: ModelInfo,
        temp: File,
        target: File
    ) {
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
            return
        }

        if (response.code == 416) {
            // The server says our Range starts past the end; the partial file is
            // unusable. Drop it so the next tap starts cleanly.
            response.close()
            temp.delete()
            emit(DownloadState.Failed("فایل ناقص بود؛ از ابتدا دوباره تلاش کن."))
            return
        }

        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            emit(DownloadState.Failed("دانلود ناموفق (کد $code)"))
            return
        }

        val body = response.body
        if (body == null) {
            response.close()
            emit(DownloadState.Failed("پاسخ خالی بود"))
            return
        }

        // A server that ignores Range returns 200 with the whole body; start over.
        val append = existing > 0L && response.code == 206
        if (append) {
            val start = contentRangeStart(response.header("Content-Range"))
            // A 206 without the header is trustworthy enough (SHA-256 still
            // guards the result); a header that names another offset is not.
            if (start != null && start != existing) {
                response.close()
                temp.delete()
                emit(DownloadState.Failed("ادامهٔ دانلود معتبر نبود؛ از ابتدا دوباره تلاش کن."))
                return
            }
        }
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
            return
        } finally {
            response.close()
        }

        if (read != info.sizeBytes) {
            emit(DownloadState.Failed("فایل ناقص است؛ دوباره دانلود کن."))
            return
        }

        if (!sha256Of(temp) { read ->
                emit(DownloadState.Verifying(read, info.sizeBytes))
            }.equals(info.sha256, ignoreCase = true)
        ) {
            temp.delete()
            emit(DownloadState.Failed("checksum مطابقت ندارد؛ فایل ناقص پاک شد."))
            return
        }

        // rename() replaces the destination atomically on Android, so a crash
        // here leaves either the old model or the new one, never neither.
        if (!temp.renameTo(target)) {
            if (target.exists() && !target.delete()) {
                temp.delete()
                emit(DownloadState.Failed("جایگزینی فایل مدل ممکن نشد."))
                return
            }
            if (!temp.renameTo(target)) {
                temp.delete()
                emit(DownloadState.Failed("ذخیرهٔ فایل مدل ممکن نشد."))
                return
            }
        }

        emit(DownloadState.Progress(read, read))
        emit(DownloadState.Completed(target))
    }

    /** `bytes 512-1023/1024` → 512, or null when the header is missing/odd. */
    private fun contentRangeStart(header: String?): Long? {
        val value = header?.trim()?.removePrefix("bytes")?.trim() ?: return null
        val first = value.substringBefore('-', "").trim()
        return first.toLongOrNull()
    }

    /** Copies a user-picked model file into the models directory. */
    suspend fun importStream(id: String, input: InputStream): File {
        modelsDir.mkdirs()
        val target = modelFile(id)
        val temp = File(modelsDir, "$id.importing")
        temp.delete()
        input.use { source ->
            temp.outputStream().use { out -> source.copyTo(out) }
        }

        // An imported file for a catalog model must be the same bytes we would
        // have downloaded; a corrupted or wrong-quant file never becomes active.
        val expected = ModelCatalog.byId(id)?.sha256
        if (!expected.isNullOrBlank() && !sha256Of(temp).equals(expected, ignoreCase = true)) {
            temp.delete()
            throw IllegalStateException("checksum mismatch")
        }

        if (!temp.renameTo(target)) {
            if (target.exists() && !target.delete()) {
                temp.delete()
                throw IllegalStateException("could not replace model")
            }
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IllegalStateException("could not store imported model")
            }
        }
        return target
    }

    private suspend fun sha256Of(
        file: File,
        onProgress: suspend (Long) -> Unit = {}
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1024 * 1024)
            var read = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
                read += n
                onProgress(read)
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
