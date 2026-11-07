package lu.fisch.canze.ui.alldata

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.dtc.DtcScreenScreenshotTest
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Compare with `docs/screenshots/xml/AllDataActivity*.png`: a Spring, the poller stopped, nothing queried. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class AllDataScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, darkTheme: Boolean) {
        val title = RuntimeEnvironment.getApplication().getString(R.string.title_activity_alldata)
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                AllDataScreen(AllDataState(DtcScreenScreenshotTest.SPRING_ECUS), onIntent = {})
            }
        }
    }

    @Test
    fun light() = capture("AllDataScreen", darkTheme = false)

    @Test
    fun dark() = capture("AllDataScreen_dark", darkTheme = true)
}
