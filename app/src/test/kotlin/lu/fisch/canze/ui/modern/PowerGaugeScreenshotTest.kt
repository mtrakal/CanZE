package lu.fisch.canze.ui.modern

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.SCREENSHOTS
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The power gauge, eco chip and power line in light, dark and Material You. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class PowerGaugeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun gauges(name: String, dark: Boolean, dynamicScheme: ColorScheme? = null) =
        compose.shot(name, dark, dynamicScheme) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GaugeCell(9.6, EcoState.ECO)
                    GaugeCell(-35.0, EcoState.REGEN)
                    GaugeCell(31.0, EcoState.NORMAL)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GaugeCell(63.0, EcoState.HIGH)
                    GaugeCell(null, EcoState.NEUTRAL)
                    GaugeCell(120.0, EcoState.HIGH)
                }
                Spacer(Modifier.height(8.dp))
                PowerLine(9.6, EcoState.ECO, ecoMode = true)
                PowerLine(-35.0, EcoState.REGEN, ecoMode = false)
                PowerLine(31.0, EcoState.NORMAL, ecoMode = false)
                PowerLine(63.0, EcoState.HIGH, ecoMode = false)
                PowerLine(null, EcoState.NEUTRAL, ecoMode = false)
                PowerLine(-100.0, EcoState.REGEN, ecoMode = false)
                PowerLine(120.0, EcoState.HIGH, ecoMode = false)
            }
        }

    @Test
    fun gaugeLight() = gauges("PowerGauge_light", dark = false)

    @Test
    fun gaugeDark() = gauges("PowerGauge_dark", dark = true)

    @Test
    fun gaugeDynamic() = gauges("PowerGauge_dynamic", dark = false, dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun powerLineMinusHundredFitsInValueWidth() {
        var limitPx = 0
        compose.setContent {
            limitPx = with(LocalDensity.current) { 160.dp.roundToPx() }
            ModernTheme(darkTheme = false) { PowerLine(-100.0, EcoState.REGEN, ecoMode = false) }
        }
        val widthPx = compose.onNodeWithTag("powerLine").fetchSemanticsNode().size.width
        assertTrue("value width $widthPx px exceeds $limitPx px", widthPx <= limitPx)
    }

    @Composable
    private fun GaugeCell(powerKw: Double?, eco: EcoState) {
        PowerGauge(
            powerKw = powerKw,
            eco = eco,
            ringRadius = 56.dp,
            strokeWidth = 12.dp,
        ) {
            Text(text = "90", style = ModernTheme.type.valueLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Renders [content] in [ModernTheme] and records it as `docs/screenshots/compose/<name>.png`. */
private fun ComposeContentTestRule.shot(
    name: String,
    dark: Boolean,
    dynamicScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    setContent {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            Column(
                Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                content()
            }
        }
    }
    onRoot().captureRoboImage("$SCREENSHOTS/$name.png")
}
