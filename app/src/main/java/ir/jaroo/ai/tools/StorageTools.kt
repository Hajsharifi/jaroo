package ir.jaroo.ai.tools

import ir.jaroo.ai.ScanSummary
import ir.jaroo.util.formatBytesPrecise

/**
 * Read-only storage answers. Deliberately free of any LiteRT-LM type so the
 * logic can be unit-tested on a plain JVM; [StorageToolSet] exposes it to the
 * model through annotations.
 *
 * There is no delete, move, or trash method: the model can inspect and propose,
 * and only the user can act through the UI.
 */
class StorageTools(private val summary: ScanSummary?) {

    fun storageSummary(): Map<String, Any> {
        val snapshot = summary ?: return noScan()
        return mapOf(
            "status" to "ok",
            "files" to snapshot.totalFiles,
            "total_size" to snapshot.totalBytes.formatBytesPrecise(),
            "trash_size" to snapshot.trashBytes.formatBytesPrecise(),
            "freed_size" to snapshot.freedBytes.formatBytesPrecise(),
            "categories" to snapshot.facts
                .filter { it.count > 0 }
                .map { fact ->
                    mapOf(
                        "tag" to fact.tag,
                        "title" to fact.title,
                        "files" to fact.count,
                        "size" to fact.bytes.formatBytesPrecise(),
                        "warning" to fact.warning
                    )
                }
        )
    }

    fun largestFiles(limit: Int = 10): List<Map<String, Any>> {
        val snapshot = summary ?: return emptyList()
        return snapshot.topFiles
            .sortedByDescending { it.bytes }
            .take(limit.coerceIn(1, 20))
            .map { file ->
                mapOf(
                    "name" to file.name,
                    "path" to file.path,
                    "size" to file.bytes.formatBytesPrecise()
                )
            }
    }

    fun category(tag: String): Map<String, Any> {
        val snapshot = summary ?: return noScan()
        val fact = snapshot.facts.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
            ?: return mapOf(
                "status" to "not_found",
                "available" to snapshot.facts.map { it.tag }
            )
        return mapOf(
            "status" to "ok",
            "tag" to fact.tag,
            "title" to fact.title,
            "files" to fact.count,
            "size" to fact.bytes.formatBytesPrecise(),
            "warning" to fact.warning
        )
    }

    fun cleanupPlan(): Map<String, Any> {
        val snapshot = summary ?: return noScan()
        val safe = snapshot.facts
            .filter { !it.warning && it.count > 0 }
            .sortedByDescending { it.bytes }

        return mapOf(
            "status" to "ok",
            "note" to "هیچ حذفی انجام نمی‌شود؛ کاربر باید در برنامه تأیید کند.",
            "steps" to safe.mapIndexed { index, fact ->
                mapOf(
                    "step" to index + 1,
                    "category" to fact.title,
                    "files" to fact.count,
                    "size" to fact.bytes.formatBytesPrecise()
                )
            }
        )
    }

    private fun noScan() = mapOf(
        "status" to "no_scan",
        "message" to "هنوز اسکنی انجام نشده است؛ اول از داشبورد اسکن کن."
    )
}
