package lu.fisch.canze.ui.charginggraph

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.R
import lu.fisch.canze.domain.charging.ChargingGraphValues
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

/** The modern charging graphs of an hour on a 22 kW wallbox in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernChargingGraphScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    /** 60 minutes from 30 % to 90 %; the power tapers in the last 15 minutes and the battery warms up. */
    private val sample: ChargingGraphPlots = (0..60).fold(ChargingGraphPlots()) { plots, minute ->
        val taper = if (minute > 45) (60 - minute) / 15.0 else 1.0
        val values = ChargingGraphValues(
            pilotCurrent = 32.0,
            chargingPower = 21.5 * taper + 1.5,
            maxChargingPower = 38.0 - minute * 0.3,
            dcChargingPower = 20.5 * taper + 1.0,
            availableEnergy = 12.0 + minute * 0.38,
            batteryTemperature = 14.0 + minute * 0.12,
        )
        plots.next(values, minute * 60_000L)
    }

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, plots: ChargingGraphPlots = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_charging_graph),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernChargingGraphScreen(plots, debugText = "427.40")
                }
            }
        }

    @Test
    fun light() {
        shot("ChargingGraphModern")
        compose.onNodeWithText(context.getString(R.string.label_BatteryTemperature)).assertIsDisplayed()
    }

    @Test
    fun dark() = shot("ChargingGraphModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ChargingGraphModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("ChargingGraphModern_nodata", plots = ChargingGraphPlots())
}
