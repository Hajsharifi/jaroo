package ir.jaroo.widget

import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

/** Persian text shown by the storage widget; kept pure so it can be tested. */
object WidgetText {

    fun freeSpace(freeBytes: Long): String =
        "فضای آزاد: ${freeBytes.formatBytesPrecise()}"

    fun total(totalBytes: Long): String =
        "از ${totalBytes.formatBytesPrecise()}"

    fun lastScan(snapshot: LastScanSnapshot?): String =
        if (snapshot == null) {
            "هنوز اسکنی انجام نشده"
        } else {
            "آخرین اسکن: ${snapshot.filesSeen.toPersianDigits()} فایل · " +
                snapshot.bytesScanned.formatBytesPrecise()
        }
}
