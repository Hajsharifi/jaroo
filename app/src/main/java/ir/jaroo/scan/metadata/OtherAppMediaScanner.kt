package ir.jaroo.scan.metadata

import android.os.Environment
import ir.jaroo.util.OtherAppMedia
import java.io.File

/**
 * Reads the media other apps keep under `Android/media`, grouped by package.
 *
 * On Android 11+ the platform no longer hands this data to a normal app
 * through MediaStore, but the files themselves stay readable with all-files
 * access, so this is the fallback that still works without the usage-access
 * permission.
 *
 * @param storageRoot the shared storage that holds the `Android/media` folder.
 */
class OtherAppMediaScanner(private val storageRoot: File) {

    constructor() : this(Environment.getExternalStorageDirectory() ?: File("/storage/emulated/0"))

    private val mediaRoot: File = File(storageRoot, "Android/media")

    /** Total bytes per owning package. Unreadable folders are skipped. */
    fun scan(): Map<String, Long> = OtherAppMedia.aggregateByPackage(scanFiles())

    /** Every media file below `Android/media`, with its size. */
    fun scanFiles(): List<OtherAppMedia.FileSize> {
        val packages = mediaRoot.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        val files = mutableListOf<OtherAppMedia.FileSize>()
        packages.forEach { packageDir ->
            if (packageDir.name.isBlank()) return@forEach
            collect(packageDir, files)
        }
        return files
    }

    private fun collect(dir: File, out: MutableList<OtherAppMedia.FileSize>) {
        val stack = ArrayDeque<File>()
        stack.addLast(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            children.forEach { child ->
                val isDirectory = runCatching { child.isDirectory }.getOrDefault(false)
                if (isDirectory) {
                    stack.addLast(child)
                } else {
                    val size = runCatching { child.length() }.getOrDefault(0L)
                    out += OtherAppMedia.FileSize(child.absolutePath, size)
                }
            }
        }
    }
}
