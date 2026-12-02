package ir.jaroo.data

import android.content.Context
import android.net.Uri
import ir.jaroo.data.db.JarooDatabase
import java.io.File

/**
 * Exports and restores the scan database (including the semantic index).
 *
 * Export uses `VACUUM INTO`, which writes a complete, consistent copy while
 * the app keeps running. Restore replaces the database file, so it is only
 * ever called after an explicit confirmation and is followed by a process
 * restart.
 *
 * Model files are not part of the backup on purpose: they are hundreds of
 * megabytes and can be re-downloaded.
 */
class BackupManager(
    private val context: Context,
    private val database: JarooDatabase
) {

    fun exportTo(uri: Uri): Boolean = runCatching {
        val snapshot = File(context.cacheDir, SNAPSHOT_NAME)
        snapshot.delete()
        database.openHelper.readableDatabase
            .execSQL("VACUUM INTO '${snapshot.absolutePath}'")

        val output = context.contentResolver.openOutputStream(uri)
            ?: return@runCatching false
        snapshot.inputStream().use { input ->
            output.use { stream -> input.copyTo(stream) }
        }
        snapshot.delete()
        true
    }.getOrDefault(false)

    fun importFrom(uri: Uri): Boolean = runCatching {
        val target = context.getDatabasePath(DB_NAME)
        val staged = File(context.cacheDir, STAGED_NAME)
        staged.delete()

        val input = context.contentResolver.openInputStream(uri)
            ?: return@runCatching false
        input.use { stream -> staged.outputStream().use { out -> stream.copyTo(out) } }

        // Reject anything that is not a SQLite file before touching the real db.
        val header = ByteArray(16)
        staged.inputStream().use { stream ->
            if (stream.read(header) < header.size) return@runCatching false
        }
        if (!String(header, Charsets.US_ASCII).startsWith("SQLite format 3")) {
            staged.delete()
            return@runCatching false
        }

        // Replace the live database; the caller closes the process afterwards.
        database.close()
        target.delete()
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        staged.copyTo(target, overwrite = true)
        staged.delete()
        true
    }.getOrDefault(false)

    companion object {
        const val DB_NAME = "jaroo.db"
        private const val SNAPSHOT_NAME = "jaroo-backup.db"
        private const val STAGED_NAME = "jaroo-restore.db"
    }
}
