package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.charging.EvseValues
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.TABLET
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

/** The modern technical charging screen of a ZOE phase 2 on AC in light, dark, Material You and before the first value. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernChargingTechScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun sample(): ChargingTechState {
        val lists = ChargingTechLists.from(app.resources, Car.ZOE_PH2)
        val values = ChargingTechValues(
            plugConnected = 1.0, acPilot = 32.0, availableChargingPower = 21.8, userSoc = 54.2, realSoc = 57.9, maxCharge = 35.5,
            availableEnergy = 27.1, batteryCurrent = -52.0, batteryVoltage = 384.0, stateOfHealth = 95.0, hvKilometers = 23456.0,
            rangeEstimate = 182.0, compartmentTemperatures = List(12) { 18.0 + it % 4 }, balancingBytes = List(12) { if (it == 5) 16.0 else 0.0 },
            mainsCurrentType = 1.0, phaseCurrents = listOf(31.5, 31.8, 31.2), phaseVoltages = listOf(231.0, 229.5, 232.4),
            interPhaseVoltages = listOf(399.0, 398.2, 401.1), mainsActivePower = 21_900.0, groundResistance = 120.0,
            supervisorState = 2.0, completionStatus = 0.0, evse = EvseValues(),
        )
        return ChargingTechViewModel.next(ChargingTechState(Car.ZOE_PH2), values, lists)
    }

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: ChargingTechState = sample()) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    app.getString(R.string.title_activity_charging),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernChargingTechScreen(state, debugText = "7ec.623203.24")
                }
            }
        }

    @Test
    fun light() {
        shot("ChargingTechModern")
        compose.onNodeWithText(app.getString(R.string.header_EVSEParameters)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dark() = shot("ChargingTechModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ChargingTechModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("ChargingTechModern_nodata", state = ChargingTechState(Car.ZOE_R90))

    /** Plan 4 (AD.4): the tiles in four columns. */
    @Test
    @Config(qualifiers = TABLET)
    fun tablet() = shot("ChargingTechModern_tablet")
}
