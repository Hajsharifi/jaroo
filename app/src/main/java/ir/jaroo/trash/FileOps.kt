package ir.jaroo.trash

import java.io.File

/**
 * The filesystem calls [TrashManager] needs, behind a seam.
 *
 * Real file moves cannot be made to fail on demand (the app runs as root on
 * many test machines), but the dangerous part is the *order* of a move against
 * its database journal. A fake implementation lets tests inject a crash or a
 * failure at each transition.
 */
interface FileOps {
    fun exists(file: File): Boolean
    fun isFile(file: File): Boolean
    fun length(file: File): Long
    fun rename(from: File, to: File): Boolean
    fun copy(from: File, to: File): Boolean
    fun delete(file: File): Boolean
}

object RealFileOps : FileOps {
    override fun exists(file: File): Boolean = file.exists()
    override fun isFile(file: File): Boolean = file.isFile
    override fun length(file: File): Long = file.length()
    override fun rename(from: File, to: File): Boolean = from.renameTo(to)
    override fun copy(from: File, to: File): Boolean = try {
        from.copyTo(to, overwrite = false)
        true
    } catch (t: Throwable) {
        false
    }

    override fun delete(file: File): Boolean = file.delete()
}
