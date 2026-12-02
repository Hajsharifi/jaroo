package ir.jaroo.trash

import android.content.Context
import android.media.MediaScannerConnection

/** Notifies the system media index after files move or are deleted. */
interface MediaStoreNotifier {
    fun onFileMoved(oldPath: String, newPath: String)
    fun onFileDeleted(path: String)
}

class AndroidMediaStoreNotifier(private val context: Context) : MediaStoreNotifier {
    override fun onFileMoved(oldPath: String, newPath: String) {
        // Only the old path is rescanned so the gallery drops it. The new path
        // lives in the trash, which has a .nomedia marker and must stay hidden.
        MediaScannerConnection.scanFile(context, arrayOf(oldPath), null, null)
    }

    override fun onFileDeleted(path: String) {
        MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
    }
}