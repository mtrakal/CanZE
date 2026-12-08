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

/** Compare with `docs/screenshots/xml/FirmwareActivity*.png` (the ECUs of a Spring, nothing read). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class FirmwareScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_firmware)

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            FirmwareScreen(FirmwareState(FirmwareKind.FIRMWARE, ecus = SPRING_ECUS), onIntent = {}, debugText = "#Debug")
        }
    }

    @Test
    fun light() = capture("FirmwareScreen", darkTheme = false)

    @Test
    fun dark() = capture("FirmwareScreen_dark", darkTheme = true)

    companion object {
        /** The ECU lines of a Dacia Spring (debug build: airbag and ESP included). */
        val SPRING_ECUS = listOf(
            "AIRBAG (Airbag)", "TDB (Instrument panel)", "EMM (Energy Management)", "ESP (ESP)",
            "EVC (Electric Vehicle Controller EVC)", "VSP (Vehicle Sound for Pedestrians)", "RADIO (Radio)", "NAV (Nav)",
            "PEB (Power Electronics Block PEB)", "EPS (Electrical Power Steering)", "UCH (Body Control Module)", "DCDC (DC-DC)",
            "RADAR (Front Radar)", "TCU (Telematics Control Unit)", "LBC (Lithium Battery Controller)", "LBC2 (Lithium Battery Controller 2)",
        )
    }
}
