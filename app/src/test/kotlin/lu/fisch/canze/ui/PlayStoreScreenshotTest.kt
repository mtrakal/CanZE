package lu.fisch.canze.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.battery.BatteryState
import lu.fisch.canze.ui.battery.ModernBatteryScreen
import lu.fisch.canze.ui.battery.SocSample
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.driving.DrivingEco
import lu.fisch.canze.ui.driving.DrivingViewModel
import lu.fisch.canze.ui.driving.ModernDrivingScreen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The large screen screenshots of the Google Play listing (dark modern style, like the phone ones):
 * an unfolded foldable and a 7 inch tablet held upright. `tools/play_screenshots.py` copies them into the
 * listing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class PlayStoreScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun screen(name: String, title: Int, content: @Composable () -> Unit) = compose.screenshot(name, darkTheme = true) {
        ModernTheme(darkTheme = true) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(title),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) { content() }
        }
    }

    private fun driving(name: String) = screen(name, R.string.title_activity_driving) {
        val state = DrivingViewModel.stateOf(drivingSample, destinationOdometer = 12_060f, tripStart = TripStart(11_900f, 20f, 3f), milesMode = false)
        ModernDrivingScreen(state, DrivingEco(EcoState.ECO, smoothedKw = 11.0, instantKw = 12.0, dynamics = 1f), onIntent = {}, debugText = "")
    }

    private fun battery(name: String) = screen(name, R.string.title_activity_battery) {
        ModernBatteryScreen(batterySample, onIntent = {}, onOpen = {}, debugText = "")
    }

    @Test
    @Config(qualifiers = FOLDABLE)
    fun drivingFoldable() = driving("Play_foldable_driving")

    @Test
    @Config(qualifiers = FOLDABLE)
    fun batteryFoldable() = battery("Play_foldable_battery")

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun drivingTablet() = driving("Play_tablet_driving")

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun batteryTablet() = battery("Play_tablet_battery")

    private companion object {
        /** A 7 inch tablet held upright: 1800 x 2880 px. */
        const val TABLET_PORTRAIT = "w600dp-h960dp-xxhdpi"

        val drivingSample = DrivingValues(
            dcPowerOut = 12.0,
            pedal = 40.0,
            totalPositiveTorque = 700.0,
            totalNegativeTorque = 0.0,
            totalPotentialResistiveWheelsTorque = -600.0,
            realSpeed = 80.0,
            stateOfCharge = 64.5,
            rangeEstimate = 150.0,
            odometer = 12_000.0,
            tripMeterB = 120.0,
            tripEnergyB = 18.0,
            ecoMode = 1.0,
        )

        val batterySample = BatteryState(
            car = Car.ZOE_R90,
            serial = "Serial: 2B3C",
            status = BatteryStatus(
                stateOfHealth = 91.0,
                realStateOfCharge = 76.0,
                userStateOfCharge = 72.0,
                cellVoltages = List(96) { 3.842 + (it * 7 % 19) * 0.001 },
                moduleTemperatures = List(12) { 24.0 + it % 3 },
            ),
            socHistory = (0..40).map { SocSample(it * 30_000L, 70.0 + it * 0.15, 66.0 + it * 0.15) },
        )
    }
}
