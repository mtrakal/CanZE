package lu.fisch.canze.ui.tires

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

/** Compare with `docs/screenshots/xml/TiresActivity*.png` (no data: dashes, TPMS controls disabled). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class TiresScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_tires)

    private fun capture(name: String, darkTheme: Boolean, debugText: String) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            TiresScreen(TiresState(), onIntent = {}, debugText = debugText)
        }
    }

    // the baselines show the last debug message of the moment
    @Test
    fun light() = capture("TiresScreen", darkTheme = false, debugText = "7ec.622006.24")

    @Test
    fun dark() = capture("TiresScreen_dark", darkTheme = true, debugText = "130.44")
}
