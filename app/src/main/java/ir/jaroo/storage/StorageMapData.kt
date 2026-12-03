package ir.jaroo.storage

import ir.jaroo.data.db.entity.ScannedFile
import java.io.File

/** Groups scanned files into the top-level folders shown on the storage map. */
object StorageMapData {

    fun topFolders(files: List<ScannedFile>, rootPath: String): List<TreemapItem> {
        val root = rootPath.trimEnd(File.separatorChar)
        return files.groupBy { file ->
            val relative = file.path.removePrefix(root).trimStart(File.separatorChar)
            val first = relative.substringBefore(File.separatorChar)
            first.ifBlank { "سایر" }
        }.map { (name, group) ->
            TreemapItem(
                label = name,
                path = name,
                sizeBytes = group.sumOf { it.sizeBytes }
            )
        }.sortedByDescending { it.sizeBytes }
    }
}
