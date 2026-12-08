package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.charging.ChargingStatus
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

/** Compare with `docs/screenshots/xml/ChargingActivity*.png` (a Spring, every field NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ChargingScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_charging)

    private fun capture(name: String, darkTheme: Boolean) {
        val nan = Double.NaN
        val state = ChargingViewModel.next(ChargingState(), ChargingStatus(nan, nan, nan, nan, nan, nan, nan, nan))
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                ChargingScreen(state, debugText = "7ec.623203.24 ... fail")
            }
        }
    }

    @Test
    fun light() = capture("ChargingScreen", darkTheme = false)

    @Test
    fun dark() = capture("ChargingScreen_dark", darkTheme = true)
}
