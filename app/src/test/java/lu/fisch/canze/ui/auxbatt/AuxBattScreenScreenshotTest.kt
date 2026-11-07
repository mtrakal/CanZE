package lu.fisch.canze.ui.auxbatt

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

/** Compare with `docs/screenshots/xml/AuxBattTechActivity*.png` (a Spring, no data: NaN, the first states). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class AuxBattScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        val lists = AuxBattStatusLists.load(app.resources, Car.SPRING)
        val noData = AuxBattState(
            voltage = "NaN",
            current = "NaN",
            dcDcLoad = "NaN",
            vehicleState = lists.vehicleState[0],
            voltageUnderLoad = "NaN",
            currentUnderLoad = "NaN",
            auxStatus = lists.auxStatus[0],
        )
        ConnectionScaffold(app.getString(R.string.title_activity_auxbatt), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            AuxBattScreen(noData, debugText = "#Debug", pollFields = false)
        }
    }

    @Test
    fun light() = capture("AuxBattScreen", darkTheme = false)

    @Test
    fun dark() = capture("AuxBattScreen_dark", darkTheme = true)
}
