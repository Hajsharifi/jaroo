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

    /** Standard storage roots that apps and the system expect to exist. */
    private val PROTECTED_NAMES = setOf(
        "DCIM", "Pictures", "Download", "Downloads", "Documents",
        "Movies", "Music", "Podcasts", "Ringtones", "Alarms",
        "Notifications", "Android"
    )

    fun deleteIfEmpty(path: String): Boolean {
        val dir = File(path)
        if (!dir.isDirectory) return false
        if (dir.name in PROTECTED_NAMES) return false
        if (dir.absolutePath.contains("/Android/media/")) return false
        val children = dir.listFiles() ?: return false
        if (children.isNotEmpty()) return false
        return dir.delete()
    }
}
