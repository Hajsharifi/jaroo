package ir.jaroo.scan.metadata

import android.os.Environment
import android.os.StatFs
import java.io.File

/** Android implementation backed by [StatFs]. */
class AndroidStorageStatsProvider(
    private val root: File = Environment.getExternalStorageDirectory()
) : StorageStatsProvider {
    override fun read(): StorageSummary {
        val stat = StatFs(root.absolutePath)
        return StorageSummary(
            totalBytes = stat.blockCountLong * stat.blockSizeLong,
            freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        )
    }
}