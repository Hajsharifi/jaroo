package ir.jaroo.ui.category

import java.io.File

/**
 * Removes a directory only when it is still truly empty.
 *
 * The check is repeated immediately before `delete`, because another app may
 * have written into the folder after the scan. A non-empty or unreadable folder
 * is never touched.
 */
object EmptyFolderCleaner {

    fun deleteIfEmpty(path: String): Boolean {
        val dir = File(path)
        if (!dir.isDirectory) return false
        val children = dir.listFiles() ?: return false
        if (children.isNotEmpty()) return false
        return dir.delete()
    }
}
