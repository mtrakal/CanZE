package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern charging history in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernChargingHistScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private val sample = ChargingHistState(
        sessions = List(10) { i ->
            ChargingSessionTexts(
                odometer = "${45210 - i * 180}",
                endStatus = if (i == 2) "Unpl c" else "Full",
                type = if (i % 3 == 1) "Quick" else "Slow",
                endSoc = if (i == 2) "64" else "100",
                endTemperature = "${18 + i % 5}",
                duration = "${95 + i * 7}",
            )
        },
        totalKwh = "8740",
        regenKwh = "1215",
        fullCharges = "212",
        partialCharges = "97",
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: ChargingHistState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    app.getString(R.string.title_activity_charging_history),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernChargingHistScreen(state, debugText = "7ec.6223c1.24")
                }
            }
        }

    @Test
    fun light() {
        shot("ChargingHistModern")
        compose.onNodeWithText("8740").assertIsDisplayed()
    }

    @Test
    fun dark() = shot("ChargingHistModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ChargingHistModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("ChargingHistModern_nodata", state = ChargingHistState())
}
