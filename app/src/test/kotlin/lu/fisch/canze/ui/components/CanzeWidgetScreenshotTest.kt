package lu.fisch.canze.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The four widget types of the battery screen, drawn by [CanzeWidget]; compare with
 * `docs/screenshots/xml/BatteryActivity*.png`. No fields: a JVM test has no device or definitions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class CanzeWidgetScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun Widgets() = ConnectionScaffold("Battery", ConnectionState.CONNECTED, {}, {}) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CanzeWidget(
                    WidgetSpec(
                        "Label", text = "State of health (%)", axisMinY = "0", axisMaxY = "0", majorTicks = "0", minorTicks = "0",
                        foregroundColor = CanzeTheme.colors.widgetForeground,
                        backgroundColor = CanzeTheme.colors.widgetBackground,
                        titleColor = CanzeTheme.colors.widgetForeground,
                    ),
                    Modifier.weight(1f).fillMaxSize(),
                )
                CanzeWidget(
                    WidgetSpec(
                        "Timeplot",
                        text = "SOC real/user (%)",
                        axisMinY = "0",
                        axisMaxY = "120",
                        majorTicks = "10",
                        minorTicks = "5",
                        foregroundColor = CanzeTheme.colors.widgetForeground,
                        backgroundColor = CanzeTheme.colors.widgetBackground,
                    ),
                    Modifier.weight(1f).fillMaxSize(),
                )
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CanzeWidget(
                    WidgetSpec(
                        "Plotter", text = "Cell Voltages (V)", axisMinY = "3", axisMaxY = "5", majorTicks = "1", minorTicks = "0",
                        foregroundColor = CanzeTheme.colors.widgetForeground,
                        backgroundColor = CanzeTheme.colors.widgetBackground,
                        titleColor = CanzeTheme.colors.widgetForeground,
                    ),
                    Modifier.weight(1f).fillMaxSize(),
                )
                CanzeWidget(
                    WidgetSpec(
                        "Plotter", text = "Battery modules temperatures (°C)", axisMinY = "0", axisMaxY = "50", majorTicks = "10",
                        minorTicks = "5",
                        showValue = false,
                        foregroundColor = CanzeTheme.colors.widgetForeground,
                        backgroundColor = CanzeTheme.colors.widgetBackground,
                        titleColor = CanzeTheme.colors.widgetForeground,
                    ),
                    Modifier.weight(1f).fillMaxSize(),
                )
            }
        }
    }

    @Test
    fun light() = compose.screenshot("widgets") { Widgets() }

    @Test
    fun dark() = compose.screenshot("widgets_dark", darkTheme = true) { Widgets() }
}
