package ir.jaroo.util

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Writes the last uncaught exception to a local file so a crash on the phone
 * can be reported by copy-paste. Nothing leaves the device.
 */
object CrashReporter {

    private const val FILE_NAME = "last-crash.txt"
    private const val MAX_CHARS = 20_000

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                File(appContext.filesDir, FILE_NAME).writeText(format(thread, throwable))
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun lastCrash(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return null
        return runCatching { file.readText().take(MAX_CHARS) }.getOrNull()
    }

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    private fun format(thread: Thread, throwable: Throwable): String = buildString {
        appendLine("زمان: ${System.currentTimeMillis()}")
        appendLine("رشته: ${thread.name}")
        appendLine(Log.getStackTraceString(throwable))
    }
}
