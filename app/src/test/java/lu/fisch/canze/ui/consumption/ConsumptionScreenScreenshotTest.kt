package lu.fisch.canze.ui.consumption

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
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

/** Compare with `docs/screenshots/xml/ConsumptionActivity*.png` (a Spring, km, no data: "0 Nm", "-"). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ConsumptionScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_consumption)

    private val noData = ConsumptionState(Car.SPRING, milesMode = false, wheelTorque = 0, instantConsumption = InstantConsumptionText.None)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            ConsumptionScreen(noData, ConsumptionLayout.STANDARD, debugText = "#Debug", pollFields = false)
        }
    }

    @Test
    fun light() = capture("ConsumptionScreen", darkTheme = false)

    @Test
    fun dark() = capture("ConsumptionScreen_dark", darkTheme = true)
}
