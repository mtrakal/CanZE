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
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.LegacyWidget
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetSpec

/** The charging graphs (was `ChargingGraphActivity`). */
@Composable
fun ChargingGraphRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    val container = CanZeApplication.container
    val viewModel = viewModel { ChargingGraphViewModel(container.observeChargingGraph) }
    // collected so the fields are polled while the screen is visible
    viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingGraph.title, onBack, onBluetoothClick) {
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
fun ChargingGraphScreen(debugText: String, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing
    val fields = { sids: List<String> -> if (pollFields) sids.joinToString(",") else null }
    val pilot = listOf(PILOT_CURRENT, CHARGING_POWER)
    val power = listOf(MAX_CHARGING_POWER, DC_CHARGING_POWER)
    val energy = listOf(AVAILABLE_ENERGY, BATTERY_TEMPERATURE)

    Column(Modifier.fillMaxSize().padding(spacing.screen)) {
        Column(Modifier.fillMaxWidth().weight(1f)) {
            LegacyWidget(
                WidgetSpec(
                    widget = "Timeplot", fieldSID = fields(pilot), text = stringResource(R.string.graph_PilotPower),
                    axisMinY = "0", axisMaxY = "64", axisMinYAlt = "0", axisMaxYAlt = "40", majorTicks = "16", minorTicks = "4",
                    colorRanges = "[{'sid':'$CHARGING_POWER','color':'$FOREGROUND','from':-40,'to':100}]",
                    timeScale = 4, intervals = intervals(pilot, INTERVAL), options = "{'$CHARGING_POWER':'alt'}",
                    backgroundColor = BACKGROUND, foregroundColor = FOREGROUND,
                ),
                Modifier.fillMaxWidth().weight(1f).padding(top = spacing.widget),
            )
            LegacyWidget(
                WidgetSpec(
                    widget = "Timeplot", fieldSID = fields(power), text = stringResource(R.string.graph_MaxRealChPwr),
                    axisMinY = "0", axisMaxY = "40,16:50,64:40,128:40", axisMinYAlt = "0", axisMaxYAlt = "40,16:50,64:40,128:40",
                    majorTicks = "10", minorTicks = "5",
                    colorRanges = "[{'sid':'$DC_CHARGING_POWER','color':'$FOREGROUND','from':-40,'to':100}]",
                    timeScale = 4, intervals = intervals(power, INTERVAL),
                    backgroundColor = BACKGROUND, foregroundColor = FOREGROUND,
                ),
                Modifier.fillMaxWidth().weight(1f).padding(top = spacing.widget),
            )
            LegacyWidget(
                WidgetSpec(
                    widget = "Timeplot", fieldSID = fields(energy), text = stringResource(R.string.graph_EnergyTemperature),
                    axisMinY = "0", axisMaxY = "25,16:56,64:45,128:45", axisMinYAlt = "0", axisMaxYAlt = "40",
                    majorTicks = "5", minorTicks = "1",
                    colorRanges = "[{'sid':'$AVAILABLE_ENERGY','color':'#3ee9ff','from':0,'to':8}," +
                        "{'sid':'$AVAILABLE_ENERGY','color':'#008a1d','from':8,'to':17}," +
                        "{'sid':'$AVAILABLE_ENERGY','color':'#ffaa17','from':17,'to':25}," +
                        "{'sid':'$BATTERY_TEMPERATURE','color':'$FOREGROUND','from':-40,'to':100}]",
                    options = "{'$AVAILABLE_ENERGY':'gradient','$BATTERY_TEMPERATURE':'alt'}",
                    // the temperature has no interval: the widget polls it at the frame rate
                    timeScale = 4, intervals = intervals(listOf(AVAILABLE_ENERGY), INTERVAL),
                    backgroundColor = BACKGROUND, foregroundColor = FOREGROUND,
                ),
                Modifier.fillMaxWidth().weight(1f).padding(vertical = spacing.widget),
            )
        }
        DebugLine(debugText)
    }
}

private const val FOREGROUND = "?android:attr/colorForeground"
private const val BACKGROUND = "?android:attr/colorBackground"

/** The `custom:intervals` JSON of a widget: every field at [ms]. */
private fun intervals(sids: List<String>, ms: Int) = sids.joinToString(",", "{", "}") { "'$it':$ms" }
