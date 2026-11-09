package lu.fisch.canze.ui.components.widgets

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.classes.Options
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.CanzeColors
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.Bar
import lu.fisch.canze.widgets.BarGraph
import lu.fisch.canze.widgets.BatteryBar
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.Kompass
import lu.fisch.canze.widgets.Label
import lu.fisch.canze.widgets.Plotter
import lu.fisch.canze.widgets.Tacho
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The widget painters with values (the time plot is left out: its grid follows the clock). The
 * screens' screenshots show the widgets without data.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class WidgetPaintersScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun Painters() {
        val colors = CanzeTheme.colors
        val w = remember(colors) { widgets(colors) }
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetPreviewCanvas(w.tacho, Modifier.weight(1f).fillMaxSize())
                WidgetPreviewCanvas(w.kompass, Modifier.weight(1f).fillMaxSize())
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetPreviewCanvas(w.bar, Modifier.weight(1f).fillMaxSize())
                WidgetPreviewCanvas(w.battery, Modifier.weight(1f).fillMaxSize())
                WidgetPreviewCanvas(w.label, Modifier.weight(1f).fillMaxSize())
            }
            WidgetPreviewCanvas(w.plotter, Modifier.fillMaxWidth().weight(1f))
            WidgetPreviewCanvas(w.barGraph, Modifier.fillMaxWidth().weight(1f))
        }
    }

    private class Widgets(
        val tacho: Drawable,
        val kompass: Drawable,
        val bar: Drawable,
        val battery: Drawable,
        val label: Drawable,
        val plotter: Drawable,
        val barGraph: Drawable,
    )

    private fun Drawable.themed(colors: CanzeColors) = apply {
        foreground = colors.widgetForeground
        background = colors.widgetBackground
        intermediate = colors.widgetForeground
        titleColor = colors.widgetForeground
    }

    private fun widgets(colors: CanzeColors): Widgets {
        val tacho = Tacho().themed(colors).apply {
            title = "Speed (km/h)"
            max = 140
            majorTicks = 20
            minorTicks = 10
            onFieldUpdateEvent(previewField(0, 87.0))
        }
        val kompass = Kompass().apply {
            title = "Balance"
            max = 30
            majorTicks = 10
            minorTicks = 5
            onFieldUpdateEvent(previewField(1, -12.0))
        }
        return Widgets(tacho, kompass, bar(), battery(), label(colors), plotter(colors), barGraph())
    }

    private fun bar() = Bar().apply {
        title = "Power (kW)"
        max = 60
        majorTicks = 20
        minorTicks = 10
        addField("preview")
        options = Options("{'preview':'gradient'}".replace("'", "\""))
        colorRanges = ColorRanges(
            "[{'sid':'preview','color':'#008a1d','from':0,'to':20},{'sid':'preview','color':'#ffaa17','from':20,'to':40},{'sid':'preview','color':'#ff0000','from':40,'to':60}]"
                .replace("'", "\""),
        )
        onFieldUpdateEvent(previewField(1, 45.0))
    }

    private fun battery() = BatteryBar().apply {
        title = "Battery (°C)"
        min = -20
        max = 40
        majorTicks = 10
        minorTicks = 5
        onFieldUpdateEvent(previewField(0, 23.0))
    }

    private fun label(colors: CanzeColors) = Label().themed(colors).apply {
        title = "State of health (%)"
        onFieldUpdateEvent(previewField(1, 96.4))
    }

    private fun plotter(colors: CanzeColors) = Plotter().themed(colors).apply {
        title = "Cell Voltages (V)"
        min = 3
        max = 5
        majorTicks = 1
        minorTicks = 0
        voltages.forEachIndexed { i, v -> onFieldUpdateEvent(previewField(2, v, sid = "cell$i")) }
    }

    private fun barGraph() = BarGraph().apply {
        title = "Cell Voltages (V)"
        min = 3
        max = 5
        majorTicks = 1
        minorTicks = 0
        // BarGraph takes fields of no particular car only
        voltages.forEachIndexed { i, v -> onFieldUpdateEvent(previewField(2, v, sid = "cell$i", options = 0)) }
    }

    private val voltages = listOf(3.91, 3.93, 3.92, 3.95, 3.90, 3.94, 3.93, 3.92)

    @Test
    fun light() = compose.screenshot("widget_painters") { Painters() }

    @Test
    fun dark() = compose.screenshot("widget_painters_dark", darkTheme = true) { Painters() }
}
