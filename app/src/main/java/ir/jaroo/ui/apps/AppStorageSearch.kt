package ir.jaroo.ui.apps

import ir.jaroo.util.AppStorageEntry

/** Filters the app-storage list by display name or package name. */
object AppStorageSearch {

    fun filter(entries: List<AppStorageEntry>, query: String): List<AppStorageEntry> {
        val needle = query.trim()
        if (needle.isEmpty()) return entries
        return entries.filter { entry ->
            entry.label.contains(needle, ignoreCase = true) ||
                entry.packageName.contains(needle, ignoreCase = true)
        }
    }
}