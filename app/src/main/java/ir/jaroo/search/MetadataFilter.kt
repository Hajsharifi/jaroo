package ir.jaroo.search

import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.photo.PhotoSource
import ir.jaroo.photo.PhotoSourceClassifier

/** Applies a parsed [MetadataQuery] to scanned files. Pure and testable. */
object MetadataFilter {

    fun apply(
        files: List<ScannedFile>,
        query: MetadataQuery,
        duplicatePaths: Set<String> = emptySet()
    ): List<ScannedFile> = files.filter { matches(it, query, duplicatePaths) }

    fun matches(
        file: ScannedFile,
        query: MetadataQuery,
        duplicatePaths: Set<String> = emptySet()
    ): Boolean {
        if (query.kinds.isNotEmpty() && query.kinds.none { it.name == file.kind }) return false
        if (query.minBytes != null && file.sizeBytes < query.minBytes) return false
        if (query.maxBytes != null && file.sizeBytes > query.maxBytes) return false
        if (query.modifiedAfter != null && file.lastModifiedEpochMs < query.modifiedAfter) return false
        if (query.modifiedBefore != null && file.lastModifiedEpochMs > query.modifiedBefore) return false
        if (query.folderContains != null &&
            !file.path.contains(query.folderContains, ignoreCase = true)
        ) {
            return false
        }
        if (query.blurry && (file.blurScore == null || file.blurScore >= 100.0)) return false
        if (query.duplicate && file.path !in duplicatePaths) return false
        if (query.screenshot &&
            PhotoSourceClassifier.classify(file.path, file.name, null) != PhotoSource.SCREENSHOT
        ) {
            return false
        }
        val text = query.text
        if (!text.isNullOrBlank() &&
            !file.name.contains(text, ignoreCase = true) &&
            !file.path.contains(text, ignoreCase = true)
        ) {
            return false
        }
        return true
    }
}
