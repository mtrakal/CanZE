package lu.fisch.canze.ui.charging

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.charging.ChargingHistory
import lu.fisch.canze.domain.charging.ChargingSession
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

/** Compare with `docs/screenshots/xml/ChargingHistActivity*.png` (a Spring, every field NaN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ChargingHistScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun capture(name: String, darkTheme: Boolean) {
        val nan = Double.NaN
        val history = ChargingHistory(
            sessions = List(ChargingHistory.SESSIONS) { ChargingSession(nan, nan, nan, nan, nan, nan) },
            totalKwh = nan,
            regenKwh = nan,
            fullCharges = nan,
            partialCharges = nan,
        )
        val state = ChargingHistViewModel.next(ChargingHistState(), history, emptyList(), emptyList())
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(app.getString(R.string.title_activity_charging_history), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                ChargingHistScreen(state, debugText = "7ec.622006.24 ... fail")
            }
        }
    }

    @Test
    fun light() = capture("ChargingHistScreen", darkTheme = false)

    @Test
    fun dark() = capture("ChargingHistScreen_dark", darkTheme = true)
}
