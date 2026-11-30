package ir.jaroo.ai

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
 * Downloads and stores GGUF model files with mandatory checksum verification,
 * and tracks the single active model.
 */
class ModelManager(
    private val modelsDir: File,
    private val client: OkHttpClient = OkHttpClient(),
    private val wifiAvailable: () -> Boolean = { true }
) {

    fun modelFile(id: String): File = File(modelsDir, "$id.gguf")

    fun activeModelFile(id: String): File? = modelFile(id).takeIf { it.isFile && it.length() > 0 }

    fun isInstalled(id: String): Boolean = activeModelFile(id) != null

    fun delete(id: String): Boolean = modelFile(id).delete()

    /**
     * Streams the model into a temporary file, verifies SHA-256 and only then
     * renames it into place. A mismatch or cancellation deletes the temp file.
     */
    fun download(info: ModelInfo): Flow<DownloadState> = flow {
        if (!info.enabled) {
            emit(DownloadState.Failed("دانلود این مدل در این نسخه فعال نیست؛ فایل GGUF را دستی نصب کن."))
            return@flow
        }
        if (!wifiAvailable()) {
            emit(DownloadState.Failed("دانلود مدل فقط روی وای‌فای مجاز است."))
            return@flow
        }
        if (info.url.isBlank() || info.sha256.isBlank()) {
            emit(DownloadState.Failed("اطلاعات مدل کامل نیست."))
            return@flow
        }

        modelsDir.mkdirs()
        val temp = File(modelsDir, "${info.id}.part")
        val target = modelFile(info.id)
        temp.delete()

        try {
            val request = Request.Builder().url(info.url).build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                emit(DownloadState.Failed("دانلود ناموفق (کد ${response.code})"))
                return@flow
            }

            val body = response.body ?: run {
                emit(DownloadState.Failed("پاسخ خالی بود"))
                return@flow
            }

            val total = body.contentLength().takeIf { it > 0 } ?: info.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var read = 0L
            var lastEmit = 0L

            body.byteStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        read += n
                        if (read - lastEmit >= 512 * 1024) {
                            lastEmit = read
                            emit(DownloadState.Progress(read, total))
                        }
                    }
                }
            }

            val actual = digest.digest().toHex()
            if (!actual.equals(info.sha256, ignoreCase = true)) {
                temp.delete()
                emit(DownloadState.Failed("checksum مطابقت ندارد؛ فایل ناقص پاک شد."))
                return@flow
            }

            if (!temp.renameTo(target)) {
                temp.delete()
                emit(DownloadState.Failed("ذخیرهٔ فایل مدل ممکن نشد."))
                return@flow
            }

            emit(DownloadState.Progress(read, read))
            emit(DownloadState.Completed(target))
        } catch (t: Throwable) {
            temp.delete()
            emit(DownloadState.Failed(t.message ?: "خطای نامشخص در دانلود"))
        }
    }.flowOn(Dispatchers.IO)

    /** Copies a user-picked GGUF into the models directory. */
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

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) sb.append(((b.toInt() and 0xFF) + 0x100).toString(16).substring(1))
        return sb.toString()
    }
}