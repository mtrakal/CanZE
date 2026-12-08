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

/** Compare with `docs/screenshots/xml/TwingoTestActivity.png`: the firmware layout without ECU list and help text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class TwingoTestScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_twingo_test)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            FirmwareScreen(FirmwareState(FirmwareKind.TWINGO), onIntent = {}, debugText = "#Debug")
        }
    }

    @Test
    fun light() = capture("TwingoTestScreen", darkTheme = false)

    @Test
    fun dark() = capture("TwingoTestScreen_dark", darkTheme = true)
}
