package ir.jaroo.util

import android.content.Context
import android.os.Environment

/** minSdk is 31, so MANAGE_EXTERNAL_STORAGE is the only path that matters. */
fun Context.hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()