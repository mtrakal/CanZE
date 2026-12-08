package lu.fisch.canze.ui.consumption

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.consumption.ConsumptionPlotValues
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.FULL_SCREEN_PLOT_TAG
import lu.fisch.canze.ui.modern.TIME_PLOT_TAG
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern consumption screen in light, dark, Material You, on a ZOE phase 2 (no range plot) and without data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernConsumptionScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = ConsumptionState(
        car = Car.ZOE_R90,
        milesMode = false,
        accelTorque = 210,
        wheelTorque = 210,
        maxBrakeTorque = 600,
        consumptionPositive = 16,
        instantConsumption = InstantConsumptionText.PerDistance(16, ConsumptionViewModel.CONSUMPTION_UNIT),
        plots = sampleConsumptionPlots(),
    )

    private fun shot(name: String, dark: Boolean = false, dynamicScheme: ColorScheme? = null, state: ConsumptionState = sample) =
        compose.screenshot(name, dark, dynamicScheme) {
            ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.title_activity_consumption),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    ModernConsumptionScreen(state, debugText = "800.6109.24 ... fail")
                }
            }
        }

    @Test
    fun light() {
        shot("ConsumptionModern")
        compose.onNodeWithText(context.getString(R.string.graph_DeltaRange)).assertIsDisplayed()
        compose.onNodeWithText("210 Nm").assertIsDisplayed()
    }

    @Test
    fun tapOpensFullScreenPlot() {
        shot("ConsumptionModern")
        compose.onAllNodesWithTag(TIME_PLOT_TAG)[0].performClick()

        compose.onNodeWithTag(FULL_SCREEN_PLOT_TAG, useUnmergedTree = true).assertExists()
        // the full-screen plot has the legend of its card
        compose.onAllNodesWithText(context.getString(R.string.consumption_legend_power)).assertCountEquals(2)
    }

    @Test
    fun dark() = shot("ConsumptionModern_dark", dark = true)

    @Test
    fun dynamic() = shot("ConsumptionModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun ph2WithoutRangePlot() {
        shot("ConsumptionModern_ph2", state = sample.copy(car = Car.ZOE_PH2))
        compose.onAllNodesWithText(context.getString(R.string.graph_DeltaRange)).assertCountEquals(0)
    }

    @Test
    fun noData() = shot("ConsumptionModern_nodata", state = ConsumptionState(Car.ZOE_R90, milesMode = false))
}

/** A drive of 10 minutes for the previews and the screenshots: values every 15 s. */
private fun sampleConsumptionPlots(): ConsumptionPlots = (0..40).fold(ConsumptionPlots()) { plots, i ->
    plots.next(
        ConsumptionPlotValues(
            power = listOf(12.0, 28.0, 4.0, -14.0, 18.0, 36.0, 9.0, -6.0)[i % 8],
            soc = 72.0 - i * 0.1,
            speed = 50.0 + (i % 10) * 7,
            consumption = 12.0 + (i % 6) * 3,
            rangeDelta = (i % 9) - 4.0,
            range = 160.0 - i * 0.4,
        ),
        now = i * 15_000L,
    )
}
