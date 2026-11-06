package lu.fisch.canze.ui.firmware

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.firmware.FirmwareKind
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

/** Compare with `docs/screenshots/xml/TwizyTestActivity.png`: the firmware layout without ECU list and help text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class TwizyTestScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_twizy_test)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            FirmwareScreen(FirmwareState(FirmwareKind.TWIZY), onIntent = {}, debugText = "#Debug")
        }
    }

    @Test
    fun light() = capture("TwizyTestScreen", darkTheme = false)

    @Test
    fun dark() = capture("TwizyTestScreen_dark", darkTheme = true)
}
