package ir.jaroo.widget

import ir.jaroo.util.formatBytesPrecise

/** Persian text shown by the storage widget; kept pure so it can be tested. */
object WidgetText {

    fun freeSpace(freeBytes: Long): String =
        "فضای آزاد: ${freeBytes.formatBytesPrecise()}"

    fun total(totalBytes: Long): String =
        "از ${totalBytes.formatBytesPrecise()}"
}
