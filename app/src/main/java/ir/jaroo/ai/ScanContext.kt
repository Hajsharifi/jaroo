package ir.jaroo.ai

import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.scan.CategoryCatalog
import ir.jaroo.util.formatBytesPrecise

/** One category fact used to ground answers. */
data class StorageFact(
    val tag: String,
    val title: String,
    val count: Int,
    val bytes: Long,
    val warning: Boolean
)

/** A named file fact for "what is this big file" questions. */
data class FileFact(
    val id: Long,
    val name: String,
    val path: String,
    val bytes: Long
)

/** Snapshot of everything the assistant is allowed to know. */
data class ScanSummary(
    val sessionId: Long,
    val totalFiles: Int,
    val totalBytes: Long,
    val freedBytes: Long,
    val trashBytes: Long,
    val facts: List<StorageFact>,
    val topFiles: List<FileFact>
) {
    val biggest: StorageFact? get() = facts.maxByOrNull { it.bytes }
    val safeCategories: List<StorageFact> get() = facts.filter { !it.warning && it.count > 0 }
}

/** Builds a grounded summary from the database. */
class ScanContextBuilder(
    private val fileRepository: FileRepository,
    private val scanRepository: ScanRepository,
    private val trashRepository: TrashRepository
) {

    suspend fun buildSummary(): ScanSummary? {
        val session = scanRepository.getLatestSession() ?: return null
        val totalFiles = fileRepository.countFilesBySession(session.id)
        val totalBytes = fileRepository.sumSizeBySession(session.id)
        val freed = trashRepository.sumPurgedSize()
        val trash = trashRepository.sumActiveSize()

        val stats = fileRepository.getTagStatsForSession(session.id)
        val counts = stats.associateBy { it.tagName }
        val facts = CategoryCatalog.orderedNames.mapNotNull { name ->
            val s = counts[name] ?: return@mapNotNull null
            val info = CategoryCatalog.info(name)
            StorageFact(
                tag = name,
                title = info.title,
                count = s.count,
                bytes = s.totalSize,
                warning = info.warning
            )
        }

        val topFiles = fileRepository
            .getAllFilesBySession(session.id)
            .sortedByDescending { it.sizeBytes }
            .take(10)
            .map { FileFact(it.id, it.name, it.path, it.sizeBytes) }

        return ScanSummary(
            sessionId = session.id,
            totalFiles = totalFiles,
            totalBytes = totalBytes,
            freedBytes = freed,
            trashBytes = trash,
            facts = facts,
            topFiles = topFiles
        )
    }

    fun toPromptContext(summary: ScanSummary, tokenBudget: Int = 1200): String =
        PromptContext.build(summary, tokenBudget)
}

/** Pure context serializer for model prompts; filenames are treated as data. */
object PromptContext {

    fun build(summary: ScanSummary, tokenBudget: Int = 1200): String {
        val sb = StringBuilder()
        sb.appendLine("SUMMARY")
        sb.appendLine("files=${summary.totalFiles} bytes=${summary.totalBytes} freed=${summary.freedBytes} trash=${summary.trashBytes}")
        sb.appendLine("CATEGORIES")
        for (f in summary.facts) {
            sb.appendLine("- ${f.tag} | ${f.title} | count=${f.count} | bytes=${f.bytes}")
        }
        sb.appendLine("TOP_FILES")
        var used = sb.length
        val charBudget = tokenBudget * 3 // rough Persian chars-per-token
        for (file in summary.topFiles) {
            val line = "- ${sanitize(file.name)} | bytes=${file.bytes}"
            if (used + line.length > charBudget) break
            sb.appendLine(line)
            used += line.length
        }
        sb.appendLine("END_SUMMARY")
        return sb.toString()
    }

    fun sanitize(value: String): String =
        value.replace("\n", " ")
            .replace("\r", " ")
            .replace("|", "/")
            .take(80)
}