package ir.jaroo.ui.apps

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppSettingsIntentTest {

    @Test
    fun theIntentOpensTheAppInfoPageOfThatPackage() {
        val intent = AppSettingsIntent.appDetails("com.android.camera")

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:com.android.camera", intent.data.toString())
    }

    @Test
    fun aPackageNameWithDigitsAndDotsIsKeptExactly() {
        val intent = AppSettingsIntent.appDetails("com.foo.bar2")

        assertEquals("package:com.foo.bar2", intent.data.toString())
    }

    @Test
    fun aBlankPackageNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AppSettingsIntent.appDetails("  ")
        }
    }
}