package lu.fisch.canze.ui.driving

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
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

/** Compare with `docs/screenshots/xml/DrivingActivity*.png` (no data: every field NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class DrivingScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_driving)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        val nan = Double.NaN
        val values = DrivingValues(nan, nan, nan, nan, nan, nan, nan, nan, nan, nan, nan)
        val state = DrivingViewModel.stateOf(values, destinationOdometer = 0f, tripStart = TripStart(0f, 0f, 0f), milesMode = false)
        ConnectionScaffold(
            title,
            ConnectionState.CONNECTED,
            onBack = {},
            onBluetoothClick = {},
            actions = { DrivingMenu(onIntent = {}) },
        ) {
            DrivingScreen(state, onIntent = {}, debugText = "7ec.623203.24 ... fail")
        }
    }

    @Test
    fun light() = capture("DrivingScreen", darkTheme = false)

    @Test
    fun dark() = capture("DrivingScreen_dark", darkTheme = true)
}
