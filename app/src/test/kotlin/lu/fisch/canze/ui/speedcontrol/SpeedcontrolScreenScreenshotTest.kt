package lu.fisch.canze.ui.speedcontrol

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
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

/** Compare with `docs/screenshots/xml/SpeedcontrolActivity*.png` (not started yet). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class SpeedcontrolScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_speedcontrol)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            SpeedcontrolScreen(SpeedcontrolState(), onIntent = {}, debugText = "7ec.622006.24 ... fail")
        }
    }

    @Test
    fun light() = capture("SpeedcontrolScreen", darkTheme = false)

    @Test
    fun dark() = capture("SpeedcontrolScreen_dark", darkTheme = true)
}
