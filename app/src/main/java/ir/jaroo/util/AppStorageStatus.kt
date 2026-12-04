package ir.jaroo.util

import android.app.AppOpsManager

/**
 * What Android's usage-access permission means for the user, in plain words.
 *
 * The permission is an app-op: the user grants it from Android's settings, and
 * the app-op mode is the only reliable way to tell "never asked" apart from
 * "explicitly refused".
 */
object AppStorageStatus {

    enum class Access {
        /** Android will report the sizes. */
        GRANTED,

        /** The user has not granted it yet. */
        MISSING,

        /** The user turned it down for this app. */
        REJECTED
    }

    /**
     * @param permissionGranted result of the raw permission check.
     * @param appOpMode [AppOpsManager] mode of `OPSTR_GET_USAGE_STATS`.
     */
    fun access(permissionGranted: Boolean, appOpMode: Int): Access = when {
        permissionGranted || appOpMode == AppOpsManager.MODE_ALLOWED -> Access.GRANTED
        appOpMode == AppOpsManager.MODE_IGNORED ||
            appOpMode == AppOpsManager.MODE_ERRORED -> Access.REJECTED
        else -> Access.MISSING
    }

    /**
     * The sentence shown above the list, or null when there is nothing to say.
     *
     * @param usedScanFallback whether the list was built from Jaroo's own scan.
     */
    fun message(
        access: Access,
        hasEntries: Boolean,
        usedScanFallback: Boolean
    ): String? = when (access) {
        Access.REJECTED -> buildString {
            append("دسترسی «آمار مصرف» برای جارو رد شده است. ")
            if (usedScanFallback) {
                append("تا وقتی آن را روشن نکنی، فقط مدیای اپ‌ها از روی اسکن جارو نشان داده می‌شود.")
            } else {
                append("بدون آن اندروید اندازهٔ داده و کش اپ‌ها را نشان نمی‌دهد.")
            }
        }

        Access.MISSING -> buildString {
            append("برای دیدن کامل سهم اپ‌ها، دسترسی «آمار مصرف» را در تنظیمات اندروید بده. ")
            if (usedScanFallback) {
                append("تا آن زمان فقط مدیای اپ‌ها از روی اسکن جارو نشان داده می‌شود.")
            }
        }

        Access.GRANTED -> when {
            hasEntries && !usedScanFallback -> null
            hasEntries && usedScanFallback ->
                "این فهرست از روی اسکن جارو ساخته شده و فقط مدیای اپ‌ها را نشان می‌دهد؛ " +
                    "داده و کش خصوصی اپ‌ها را اندروید گزارش نکرده است."
            !hasEntries && usedScanFallback ->
                "اندروید اطلاعات حافظه را برنگرداند؛ این فهرست از روی اسکن جارو ساخته شده است."
            else ->
                "دسترسی داده شده، ولی اندروید اطلاعات حافظه را برنگرداند. گزارش عیب‌یابی را ببین."
        }
    }
}
