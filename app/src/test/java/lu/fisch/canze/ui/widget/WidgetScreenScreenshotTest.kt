package lu.fisch.canze.ui.widget

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.interfaces.DrawSurfaceInterface
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.colorOf
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetFactory
import lu.fisch.canze.widgets.WidgetSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compare with `docs/screenshots/xml/WidgetActivity.png`: the cell voltages plotter of the battery
 * screen opened full screen (no data; the baseline has its 72 Spring fields, here it has none).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class WidgetScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun CellVoltages() {
        val colors = CanzeTheme.colors
        val drawable = remember {
            val fg = "?android:attr/colorForeground"
            val spec = WidgetSpec(
                widget = "Plotter", text = "Cell Voltages (V)", axisMinY = "3", axisMaxY = "5", majorTicks = "1", minorTicks = "0",
                foregroundColor = fg, backgroundColor = "?android:attr/colorBackground", titleColor = fg,
            )
            val surface = object : DrawSurfaceInterface {
                override fun repaint() = Unit
            }
            WidgetFactory.create(spec, surface) { colorOf(it, colors) }?.drawable
        }
        ConnectionScaffold(drawable?.title.orEmpty(), ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            WidgetScreen(drawable, pollFields = false)
        }
    }

    @Test
    fun light() = compose.screenshot("WidgetScreen", darkTheme = false) { CellVoltages() }

    @Test
    fun dark() = compose.screenshot("WidgetScreen_dark", darkTheme = true) { CellVoltages() }
}
