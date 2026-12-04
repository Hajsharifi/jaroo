package ir.jaroo.ui.apps

import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * The one way a normal app hands the user over to Android's own storage
 * controls: the official app-info page of a package.
 */
object AppSettingsIntent {

    /**
     * Build an intent that opens the official app-info page for [packageName].
     *
     * @param packageName the target package; must not be blank.
     */
    fun appDetails(packageName: String): Intent {
        require(packageName.isNotBlank()) { "package name must not be blank" }
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
    }
}