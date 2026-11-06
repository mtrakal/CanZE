package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Compare with `docs/screenshots/xml/ChargingTechActivity*.png` (a Spring, every field NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ChargingTechScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    /** The baseline: a Spring whose fields were all updated with NaN. */
    private fun baselineState(): ChargingTechState {
        val res = app.resources
        val lists = ChargingTechLists(
            plugStatus = res.getStringArray(R.array.list_PlugStatus).toList(),
            mainsCurrentType = res.getStringArray(R.array.list_MainsCurrentType).toList(),
            supervisorState = res.getStringArray(R.array.list_SupervisorState).toList(),
            completionStatus = res.getStringArray(R.array.list_CompletionStatus).toList(),
        )
        val nan = Double.NaN
        val values = ChargingTechValues(
            plugConnected = nan, acPilot = nan, availableChargingPower = nan, userSoc = nan, realSoc = nan, maxCharge = nan,
            availableEnergy = nan, batteryCurrent = nan, batteryVoltage = nan, stateOfHealth = nan, hvKilometers = nan,
            rangeEstimate = nan, compartmentTemperatures = List(12) { nan }, balancingBytes = List(12) { nan },
            mainsCurrentType = nan, phaseCurrents = List(3) { nan }, mainsActivePower = nan, groundResistance = nan,
            supervisorState = nan, completionStatus = nan,
        )
        return ChargingTechViewModel.next(ChargingTechState(Car.SPRING), values, lists)
    }

    private fun capture(name: String, darkTheme: Boolean) {
        val state = baselineState()
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(app.getString(R.string.title_activity_charging), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                ChargingTechScreen(state, debugText = "7ec.623203.24 ... fail")
            }
        }
    }

    @Test
    fun light() = capture("ChargingTechScreen", darkTheme = false)

    @Test
    fun dark() = capture("ChargingTechScreen_dark", darkTheme = true)
}
