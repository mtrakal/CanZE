package lu.fisch.canze.ui.dtc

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

/** Compare with `docs/screenshots/xml/DtcActivity*.png`: a Spring, the poller stopped, "Ready". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class DtcScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    private fun capture(name: String, darkTheme: Boolean) {
        val log = string(R.string.help_DTC) + string(R.string.message_PollerStopping) + string(R.string.message_Ready)
        compose.screenshot(name, darkTheme) {
            ConnectionScaffold(string(R.string.title_activity_dtc), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
                DtcScreen(DtcState(SPRING_ECUS, 0, log), onIntent = {})
            }
        }
    }

    @Test
    fun light() = capture("DtcScreen", darkTheme = false)

    @Test
    fun dark() = capture("DtcScreen_dark", darkTheme = true)

    companion object {
        /** The ECUs a Spring lists (`Spring/_Ecus.csv`, a debug build). */
        val SPRING_ECUS = listOf(
            "AIRBAG", "TDB", "EMM", "ESP", "EVC", "VSP", "RADIO", "NAV", "PEB", "EPS", "UCH", "DCDC", "RADAR", "TCU", "LBC", "LBC2",
        )
    }
}
