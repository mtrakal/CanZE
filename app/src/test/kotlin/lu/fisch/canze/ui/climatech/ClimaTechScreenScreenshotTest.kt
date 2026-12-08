package lu.fisch.canze.ui.climatech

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

/**
 * Compare with `docs/screenshots/xml/ClimaTechActivity*.png` (a Spring, no data: every value "-");
 * `ClimaTechScreen_zoe` shows the ZOE layout, which has no baseline.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ClimaTechScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_clima_tech)

    private fun capture(name: String, car: Car, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            ClimaTechScreen(ClimaTechState(car), debugText = "#Debug", pollFields = false)
        }
    }

    @Test
    fun light() = capture("ClimaTechScreen", Car.SPRING, darkTheme = false)

    @Test
    fun dark() = capture("ClimaTechScreen_dark", Car.SPRING, darkTheme = true)

    @Test
    fun zoe() = capture("ClimaTechScreen_zoe", Car.ZOE_R90, darkTheme = false)
}
