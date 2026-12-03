package ir.jaroo.util

import ir.jaroo.data.db.entity.ScannedFile

/**
 * CSV export for scan results. Pure so the escaping rules are testable; the
 * caller only supplies the output stream.
 */
object CsvExporter {

    val HEADER = listOf(
        "name",
        "path",
        "size_bytes",
        "mime_type",
        "kind",
        "last_modified_epoch_ms",
        "is_deleted"
    )

    fun escape(value: String?): String {
        val text = value ?: ""
        val needsQuotes = text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"${text.replace("\"", "\"\"")}\"" else text
    }

    fun row(file: ScannedFile): String = listOf(
        file.name,
        file.path,
        file.sizeBytes.toString(),
        file.mimeType,
        file.kind,
        file.lastModifiedEpochMs.toString(),
        if (file.isDeleted) "1" else "0"
    ).joinToString(",") { escape(it) }

    fun render(files: List<ScannedFile>): String = buildString {
        appendLine(HEADER.joinToString(","))
        files.forEach { appendLine(row(it)) }
    }
}
