package lu.fisch.canze.ui.modern

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.cansee.CanSeeIntent
import lu.fisch.canze.ui.cansee.CanSeeState
import lu.fisch.canze.ui.cansee.CanSeeWifiMode
import lu.fisch.canze.ui.cansee.ModernCanSeeScreen
import lu.fisch.canze.ui.components.LocalSettingRowColors
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.modernSettingRowColors
import lu.fisch.canze.ui.logging.LoggingIntent
import lu.fisch.canze.ui.logging.LoggingState
import lu.fisch.canze.ui.logging.ModernLoggingScreen
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.settings.CustomButtonsIntent
import lu.fisch.canze.ui.settings.CustomButtonsState
import lu.fisch.canze.ui.settings.ModernCustomButtonsScreen
import lu.fisch.canze.ui.settings.SettingsScreen
import lu.fisch.canze.ui.settings.SettingsState
import lu.fisch.canze.ui.settings.SettingsViewModel
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern settings and its sub-screens (data logger, CanSee) in light and dark; their controls send intents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernSettingsScreensScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, title: String, dark: Boolean, content: @Composable () -> Unit) =
        compose.screenshot(name, dark) {
            ModernTheme(darkTheme = dark) {
                val scheme = MaterialTheme.colorScheme
                SettingsScaffold(
                    title,
                    onBack = {},
                    onCancel = null,
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) { content() }
            }
        }

    private val settings = SettingsState(
        devices = listOf(SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI)),
        device = SettingsViewModel.VALUE_WIFI,
        deviceAddress = "10.0.2.2:35000",
        deviceAddressEnabled = true,
        deviceType = "ELM327Wifi",
        isotpFields = true,
        carModel = CarInfo.CAR_X10PH2.toInt(),
        startupChoices = listOf(SettingChoice("-- Main --", "tab:main")),
        startup = "tab:main",
        debugLog = true,
        versionInfo = "Version:2.0 (debug) Build:2026-11-13",
    )

    private fun settings(name: String, dark: Boolean) = shot(name, "Settings", dark) {
        CompositionLocalProvider(LocalSettingRowColors provides modernSettingRowColors()) {
            SettingsScreen(settings, onIntent = {})
        }
    }

    @Test
    fun settingsLight() = settings("SettingsModern", dark = false)

    @Test
    fun settingsDark() = settings("SettingsModern_dark", dark = true)

    private val custom = CustomButtonsState(
        all = listOf("CONSUMPTION", "CHARGING", "BATTERY", "DRIVING", "CLIMATE", "TIRES"),
        selected = listOf("BATTERY", "DRIVING", "RANGE"),
        allPosition = 2,
        selectedHighlight = 1,
    )

    @Test
    fun customButtonsLight() {
        val intents = mutableListOf<CustomButtonsIntent>()
        shot("CustomButtonsModern", "Custom buttons", dark = false) { ModernCustomButtonsScreen(custom, onIntent = { intents += it }) }

        compose.onNodeWithText("Up").performClick()
        assertEquals(listOf(CustomButtonsIntent.Up), intents)
    }

    @Test
    fun customButtonsDark() = shot("CustomButtonsModern_dark", "Custom buttons", dark = true) { ModernCustomButtonsScreen(custom, onIntent = {}) }

    private val speed = LoggableField("5d7.0", "5d7.0 : Speed [km/h]")
    private val soc = LoggableField("42e.0", "42e.0 : User SOC [%]")
    private val logging = LoggingState(fields = listOf(speed, soc), logged = listOf(LoggedField(speed, 5), LoggedField(soc, 60)))

    @Test
    fun loggingLight() {
        val intents = mutableListOf<LoggingIntent>()
        shot("LoggingModern", "CanZE", dark = false) { ModernLoggingScreen(logging, onIntent = { intents += it }) }

        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf(LoggingIntent.Add), intents)
    }

    @Test
    fun loggingDark() = shot("LoggingModern_dark", "CanZE", dark = true) { ModernLoggingScreen(logging, onIntent = {}) }

    private val canSee = CanSeeState(wifiMode = CanSeeWifiMode.entries.last(), ssid = "CanSee", password = "secret12", leds = true)

    @Test
    fun canSeeLight() {
        val intents = mutableListOf<CanSeeIntent>()
        shot("CanSeeModern", "CanSee", dark = false) { ModernCanSeeScreen(canSee, onIntent = { intents += it }) }

        compose.onNodeWithText("Serial Debugging").performClick()
        compose.onNodeWithText(CanSeeWifiMode.entries.first().label).performClick()
        assertEquals(listOf(CanSeeIntent.SetSerialDebugging(true), CanSeeIntent.SelectWifiMode(CanSeeWifiMode.entries.first())), intents)
    }

    @Test
    fun canSeeDark() = shot("CanSeeModern_dark", "CanSee", dark = true) { ModernCanSeeScreen(canSee, onIntent = {}) }
}
