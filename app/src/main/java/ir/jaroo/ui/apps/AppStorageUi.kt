package ir.jaroo.ui.apps

import android.app.AppOpsManager
import ir.jaroo.scan.metadata.AppStorageDiagnostics
import ir.jaroo.util.AppStorageEntry
import ir.jaroo.util.AppStorageRanking
import ir.jaroo.util.AppStorageStatus
import ir.jaroo.util.UnusedApps

/** Everything the app-storage screen shows, in one immutable state. */
data class AppStorageUiState(
    val loading: Boolean = true,
    val entries: List<AppStorageEntry> = emptyList(),
    val access: AppStorageStatus.Access = AppStorageStatus.Access.MISSING,
    val appOpMode: Int = AppOpsManager.MODE_DEFAULT,
    /** `android`, `scan` or `none`. */
    val source: String = "android",
    val failures: Int = 0,
    val diagnostics: AppStorageDiagnostics? = null,
    val message: String? = null,
    /** Apps Android says have not been opened for a long time. */
    val unused: List<AppStorageEntry> = emptyList()
) {
    val totalBytes: Long
        get() = AppStorageRanking.total(entries)

    val unusedBytes: Long
        get() = UnusedApps.totalBytes(unused)

    /** True when Android will report the sizes. */
    val permissionGranted: Boolean
        get() = access == AppStorageStatus.Access.GRANTED

    /** True when the list was built from Jaroo's own scan. */
    val usedScanFallback: Boolean
        get() = source == "scan"

    /** The permission card is only useful when something is missing. */
    val showPermissionCard: Boolean
        get() = access != AppStorageStatus.Access.GRANTED
}

/** Pure state builder for the app-storage screen. */
object AppStorageUi {

    /**
     * State shown while the sizes are being read.
     *
     * @param permissionGranted the raw permission check, kept apart from the
     *   app-op mode so the report never claims more than Android said.
     */
    fun pending(
        access: AppStorageStatus.Access,
        appOpMode: Int,
        permissionGranted: Boolean
    ): AppStorageUiState =
        AppStorageUiState(
            loading = true,
            access = access,
            appOpMode = appOpMode,
            diagnostics = AppStorageDiagnostics(
                permissionGranted = permissionGranted,
                appOpMode = appOpMode,
                appOpLabel = appOpLabel(appOpMode),
                volumes = emptyList(),
                volumeStats = emptyList(),
                packageCount = 0,
                successCount = 0,
                failureCount = 0,
                lastError = null,
                usedUuid = "",
                usedMethod = "pending",
                source = "pending"
            )
        )

    /** State shown once the sizes are known. */
    fun loaded(
        access: AppStorageStatus.Access,
        appOpMode: Int,
        entries: List<AppStorageEntry>,
        diagnostics: AppStorageDiagnostics,
        unused: List<AppStorageEntry> = emptyList()
    ): AppStorageUiState {
        val ranked = AppStorageRanking.rank(entries)
        val source = diagnostics.source
        return AppStorageUiState(
            loading = false,
            entries = ranked,
            access = access,
            appOpMode = appOpMode,
            source = source,
            failures = diagnostics.failureCount,
            diagnostics = diagnostics,
            message = AppStorageStatus.message(
                access = access,
                hasEntries = ranked.isNotEmpty(),
                usedScanFallback = source == "scan"
            ),
            unused = unused
        )
    }

    /** Where the numbers came from, in Persian. */
    fun sourceLabel(source: String): String = when (source) {
        "android" -> "اندروید"
        "scan" -> "اسکن جارو"
        "pending" -> "در حال خواندن"
        else -> "بدون داده"
    }

    /** Title of the permission card. */
    fun permissionTitle(access: AppStorageStatus.Access): String = when (access) {
        AppStorageStatus.Access.REJECTED -> "دسترسی آمار مصرف رد شده"
        AppStorageStatus.Access.MISSING -> "دسترسی آمار مصرف لازم است"
        AppStorageStatus.Access.GRANTED -> "دسترسی آمار مصرف فعال است"
    }

    /** Body of the permission card. */
    fun permissionBody(access: AppStorageStatus.Access): String = when (access) {
        AppStorageStatus.Access.REJECTED ->
            "اندروید اجازهٔ دیدن اندازهٔ داده و کش اپ‌ها را نداده است. " +
                "تا وقتی آن را روشن نکنی، فقط مدیای اپ‌ها از روی اسکن جارو نشان داده می‌شود."
        AppStorageStatus.Access.MISSING ->
            "اندروید اندازهٔ داده و کش هر اپ را فقط با این دسترسی نشان می‌دهد. " +
                "هیچ اطلاعاتی از گوشی خارج نمی‌شود."
        AppStorageStatus.Access.GRANTED ->
            "اندروید اندازهٔ داده و کش اپ‌ها را گزارش می‌کند."
    }

    /**
     * The part of an app's footprint that no app is allowed to see on
     * Android 11+, stated honestly instead of hidden.
     */
    fun platformNote(): String =
        "نکته: پوشه‌های Android/data و Android/obb اپ‌های دیگر روی اندروید ۱۱ به بعد " +
            "قابل خواندن نیستند؛ بنابراین بخشی از حجم هر اپ ذاتاً قابل اندازه‌گیری نیست."

    /** Tells the user where the clear buttons are, in Persian. */
    fun guideText(): String =
        "برای آزادسازی حافظه: «تنظیمات» را بزنید، بعد «حافظه»، و بعد " +
            "«پاک کردن حافظهٔ نهان» را انتخاب کنید."

    /** Shown when the search box matches nothing. */
    fun emptySearchText(): String = "برای این عبارت نتیجه‌ای پیدا نشد."

    private fun appOpLabel(mode: Int): String = when (mode) {
        AppOpsManager.MODE_ALLOWED -> "allowed"
        AppOpsManager.MODE_IGNORED -> "ignored"
        AppOpsManager.MODE_ERRORED -> "errored"
        AppOpsManager.MODE_DEFAULT -> "default"
        AppOpsManager.MODE_FOREGROUND -> "foreground"
        else -> "unknown($mode)"
    }
}
