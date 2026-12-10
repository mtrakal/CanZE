package lu.fisch.canze.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern settings; compare with the canvas "CanZE redesign", row "Settings and menu". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernSettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun settings(name: String, dark: Boolean) = compose.screenshot(name, dark) {
        ModernTheme(darkTheme = dark) { ModernSettingsScreen(modernPreviewState, onIntent = {}) }
    }

    @Test
    fun dark() = settings("SettingsModernRedesign_dark", dark = true)

    @Test
    fun light() = settings("SettingsModernRedesign", dark = false)

    @Test
    fun limits() = compose.screenshot("SettingsModernLimits_dark", darkTheme = true) {
        ModernTheme(darkTheme = true) { Column { LimitsSheet(15, 40, {}, {}) } }
    }

    @Test
    fun dongle() = compose.screenshot("SettingsModernDongle_dark", darkTheme = true) {
        ModernTheme(darkTheme = true) { Column { DongleSheet(modernPreviewState, {}, {}) } }
    }
}
