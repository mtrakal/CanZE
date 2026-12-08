package lu.fisch.canze.ui.fieldtest

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.fieldtest.FieldTestValue
import lu.fisch.canze.domain.fieldtest.ObserveFieldTestUseCase
import lu.fisch.canze.domain.obd.FieldInfo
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
 * Compare with `docs/screenshots/xml/FieldTestActivity.png` (a Spring: three fields NaN, the
 * hydraulic brake torque never comes; no dark baseline).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class FieldTestScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val title get() = RuntimeEnvironment.getApplication().getString(R.string.title_activity_fieldtest)

    private val values = listOf(
        FieldTestValue(ObserveFieldTestUseCase.PEB_TORQUE, FieldInfo("PEBTorque", "N·m", 0), Double.NaN),
        FieldTestValue(
            ObserveFieldTestUseCase.MIN_EFFECTIVE_TORQUE,
            FieldInfo("Minimum effective torque that can be requested to the electrical motor (EM)", "N.m", 0),
            Double.NaN,
        ),
        FieldTestValue(ObserveFieldTestUseCase.PEDAL, FieldInfo("Accelerator pedal position", "-", 0), Double.NaN),
        FieldTestValue(ObserveFieldTestUseCase.HYDRAULIC_BRAKE_TORQUE, null),
    )

    private fun capture(name: String, darkTheme: Boolean) = compose.screenshot(name, darkTheme) {
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            FieldTestScreen(FieldTestViewModel.stateOf(values, reduction = 9.32), debugText = "77e.623025.24 ... fail")
        }
    }

    @Test
    fun light() = capture("FieldTestScreen", darkTheme = false)

    @Test
    fun dark() = capture("FieldTestScreen_dark", darkTheme = true)
}
