package lu.fisch.canze.ui.settings

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Compare with `docs/screenshots/xml/SettingsCustomActivity.png` (nothing picked, nothing chosen). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class CustomButtonsScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val all = listOf(
        "CONSUMPTION", "CHARGING", "BATTERY", "DRIVING", "CLIMATE", "BRAKING", "AVG SPEED", "CHARGING TECH", "CHARGING GRAPHS",
        "CHARGING PREDICTION", "CHARGING HISTORY", "LEAK CURRENTS", "VOLTAGE HEATMAP", "RANGE", "DTC READOUT", "FIRMWARE",
        "ELM TESTING", "12 VOLT BATT", "TIRES",
    )

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        SettingsScaffold("Custom fragment settings", onBack = {}, onCancel = {}) {
            CustomButtonsScreen(CustomButtonsState(all, selected = emptyList()), onIntent = {})
        }
    }

    @Test
    fun light() = capture("CustomButtonsScreen", darkTheme = false)

    @Test
    fun dark() = capture("CustomButtonsScreen_dark", darkTheme = true)
}
