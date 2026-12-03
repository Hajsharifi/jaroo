package ir.jaroo.documents

import java.io.File
import java.util.zip.ZipInputStream

/**
 * Extracts plain text from the formats Android can read without a new native
 * dependency: txt/md/csv/json/xml/html and docx (a zip of XML). PDF text
 * extraction needs a library that is not available offline, so it returns null.
 */
object DocumentTextExtractor {

    private const val MAX_FILE_BYTES = 5_000_000L
    private const val MAX_CHARS = 200_000

    fun extract(path: String): String? {
        val file = File(path)
        if (!file.isFile || file.length() > MAX_FILE_BYTES) return null
        return when (file.extension.lowercase()) {
            "txt", "md", "csv", "json", "xml", "html", "htm" -> readText(file)
            "docx" -> readDocx(file)
            else -> null
        }
    }

    fun isSupported(path: String): Boolean = when (File(path).extension.lowercase()) {
        "txt", "md", "csv", "json", "xml", "html", "htm", "docx" -> true
        else -> false
    }

    private fun readText(file: File): String? = runCatching {
        file.readText().take(MAX_CHARS)
    }.getOrNull()

    private fun readDocx(file: File): String? = runCatching {
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    // A docx paragraph is a <w:p>; its runs are <w:t>. A small
                    // tag strip is enough for text extraction and avoids an
                    // XML parser that unit tests cannot instantiate.
                    val xml = zip.readBytes().toString(Charsets.UTF_8)
                    val text = xml
                        .replace(Regex("</w:p>"), "\n")
                        .replace(Regex("<[^>]+>"), "")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&apos;", "'")
                        .trim()
                    return text.take(MAX_CHARS)
                }
                entry = zip.nextEntry
            }
            null
        }
    }.getOrNull()
}
