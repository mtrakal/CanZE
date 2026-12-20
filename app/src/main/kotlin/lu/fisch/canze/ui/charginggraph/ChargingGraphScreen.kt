package lu.fisch.canze.ui.charginggraph

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.AVAILABLE_ENERGY
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.BATTERY_TEMPERATURE
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.CHARGING_POWER
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.DC_CHARGING_POWER
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.INTERVAL
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.MAX_CHARGING_POWER
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase.Companion.PILOT_CURRENT
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.toWidgetHex

/** The charging graphs (was `ChargingGraphActivity`). */
@Composable
fun ChargingGraphRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingGraphViewModel =
        viewModel { ChargingGraphViewModel(CanZeApplication.container.observeChargingGraph, dispatchers = CanZeApplication.container.dispatchers) },
) {
    // collected so the fields are polled while the screen is visible
    viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingGraph.title, onBack, onBluetoothClick, modifier) {
        ChargingGraphScreen(rememberDebugText())
    }
}

/**
 * `activity_charging_graph.xml` 1:1: three time plots (pilot current / charging power, maximum /
 * DC charging power, available energy / temperature) and the debug line.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun ChargingGraphScreen(debugText: String, modifier: Modifier = Modifier, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            PilotPowerPlot(
                pollFields,
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = spacing.widget),
            )
            ChargingPowerPlot(
                pollFields,
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = spacing.widget),
            )
            EnergyPlot(
                pollFields,
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = spacing.widget),
            )
        }
        DebugLine(debugText)
    }
}

/** Pilot current and charging power. */
@Composable
private fun PilotPowerPlot(pollFields: Boolean, modifier: Modifier = Modifier) {
    val sids = listOf(PILOT_CURRENT, CHARGING_POWER)
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = fields(sids, pollFields), text = stringResource(R.string.graph_PilotPower),
            axisMinY = "0", axisMaxY = "64", axisMinYAlt = "0", axisMaxYAlt = "40", majorTicks = "16", minorTicks = "4",
            colorRanges = "[{'sid':'$CHARGING_POWER','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':-40,'to':100}]",
            timeScale = TIME_SCALE, intervals = intervals(sids, INTERVAL), options = "{'$CHARGING_POWER':'alt'}",
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

/** Maximum battery charging power and DC charging power. */
@Composable
private fun ChargingPowerPlot(pollFields: Boolean, modifier: Modifier = Modifier) {
    val sids = listOf(MAX_CHARGING_POWER, DC_CHARGING_POWER)
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = fields(sids, pollFields), text = stringResource(R.string.graph_MaxRealChPwr),
            axisMinY = "0", axisMaxY = "40,16:50,64:40,128:40", axisMinYAlt = "0", axisMaxYAlt = "40,16:50,64:40,128:40",
            majorTicks = "10", minorTicks = "5",
            colorRanges = "[{'sid':'$DC_CHARGING_POWER','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':-40,'to':100}]",
            timeScale = TIME_SCALE, intervals = intervals(sids, INTERVAL),
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

/** Available energy (coloured by level) and battery temperature. */
@Composable
private fun EnergyPlot(pollFields: Boolean, modifier: Modifier = Modifier) {
    val sids = listOf(AVAILABLE_ENERGY, BATTERY_TEMPERATURE)
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = fields(sids, pollFields), text = stringResource(R.string.graph_EnergyTemperature),
            axisMinY = "0", axisMaxY = "25,16:56,64:45,128:45", axisMinYAlt = "0", axisMaxYAlt = "40",
            majorTicks = "5", minorTicks = "1",
            colorRanges = "[{'sid':'$AVAILABLE_ENERGY','color':'#3ee9ff','from':0,'to':8}," +
                "{'sid':'$AVAILABLE_ENERGY','color':'#008a1d','from':8,'to':17}," +
                "{'sid':'$AVAILABLE_ENERGY','color':'#ffaa17','from':17,'to':25}," +
                "{'sid':'$BATTERY_TEMPERATURE','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':-40,'to':100}]",
            options = "{'$AVAILABLE_ENERGY':'gradient','$BATTERY_TEMPERATURE':'alt'}",
            // the temperature has no interval: the widget polls it at the frame rate
            timeScale = TIME_SCALE, intervals = intervals(listOf(AVAILABLE_ENERGY), INTERVAL),
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

/** The `custom:fieldSID` of a widget; null draws it without polling (screenshot tests). */
private fun fields(sids: List<String>, pollFields: Boolean) = if (pollFields) sids.joinToString(",") else null

/** `custom:timeScale` of the graphs. */
private const val TIME_SCALE = 4

/** The `custom:intervals` JSON of a widget: every field at [ms]. */
private fun intervals(sids: List<String>, ms: Int) = sids.joinToString(",", "{", "}") { "'$it':$ms" }

@PreviewAll
@Composable
private fun ChargingGraphScreenPreview() = CanzePreview {
    ChargingGraphScreen(debugText = "#Debug", pollFields = false)
}
