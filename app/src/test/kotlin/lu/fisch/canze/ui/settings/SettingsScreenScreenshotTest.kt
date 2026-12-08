package lu.fisch.canze.ui.settings

import android.app.Application
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compare with `docs/screenshots/xml/SettingsActivity.png` (top) and `SettingsActivity_3.png`
 * (scrolled to the end): the WiFi dongle of the baseline emulator, Dacia Spring, debug log on.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class SettingsScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = SettingsState(
        devices = listOf(
            SettingChoice("HTTP Gateway\n-", "Http"),
            SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
        ),
        device = SettingsViewModel.VALUE_WIFI,
        deviceAddress = "10.0.2.2:35000",
        deviceAddressEnabled = true,
        deviceType = "ELM327Wifi",
        isotpFields = true,
        carModel = CarInfo.CAR_SPRING.toInt(),
        startupChoices = listOf(SettingChoice("-- Main --", "tab:main")),
        startup = "tab:main",
        debugLog = true,
        versionInfo = "Version:1.68 (debug-debug) Build:2026-11-06 14:57:36",
    )

    private fun capture(name: String, darkTheme: Boolean, atEnd: Boolean = false) = compose.screenshot(name, darkTheme) {
        SettingsScaffold("Settings", onBack = {}, onCancel = {}) {
            // past the last item: the list stops at its end
            SettingsScreen(state, onIntent = {}, listState = rememberLazyListState(if (atEnd) END else 0))
        }
    }

    @Test
    fun light() = capture("SettingsScreen", darkTheme = false)

    @Test
    fun dark() = capture("SettingsScreen_dark", darkTheme = true)

    @Test
    fun end() = capture("SettingsScreen_3", darkTheme = false, atEnd = true)

    private companion object {
        const val END = 100
    }
}
