package lu.fisch.canze.ui.components

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Compare with the app bar of `docs/screenshots/xml/BatteryActivity*.png`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ConnectionScaffoldScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun connected() = compose.screenshot("scaffold_connected") {
        ConnectionScaffold("Battery", ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {}
    }

    @Test
    fun disconnectedDark() = compose.screenshot("scaffold_disconnected_dark", darkTheme = true) {
        ConnectionScaffold("Battery", ConnectionState.DISCONNECTED, onBack = {}, onBluetoothClick = {}) {}
    }
}
