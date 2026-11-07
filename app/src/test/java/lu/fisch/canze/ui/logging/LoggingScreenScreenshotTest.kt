package lu.fisch.canze.ui.logging

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** No XML baseline (only offered for a CanSee dongle): check against `activity_logging.xml` / `logger_field.xml`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class LoggingScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, darkTheme: Boolean) {
        val title = RuntimeEnvironment.getApplication().getString(R.string.app_name)
        val speed = LoggableField("5d7.0", "5d7.0 : Speed [km/h]")
        val power = LoggableField("800.6109.24", "800.6109.24 : Power [kW]")
        compose.screenshot(name, darkTheme) {
            SettingsScaffold(title, onBack = {}, onCancel = null, showUp = false) {
                LoggingScreen(
                    LoggingState(fields = listOf(speed, power), logged = listOf(LoggedField(speed, 5), LoggedField(power, 60))),
                    onIntent = {},
                )
            }
        }
    }

    @Test
    fun light() = capture("LoggingScreen", darkTheme = false)

    @Test
    fun dark() = capture("LoggingScreen_dark", darkTheme = true)
}
