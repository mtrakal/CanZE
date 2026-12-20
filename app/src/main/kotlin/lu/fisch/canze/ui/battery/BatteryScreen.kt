package lu.fisch.canze.ui.battery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase.Companion.INTERVAL_SLOW
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase.Companion.INTERVAL_SOC
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.HtmlInfoBar
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.toWidgetHex

/**
 * The battery screen (was `BatteryActivity`): ViewModel, effects, scaffold. The template for every
 * converted screen: a `…Route` wires the ViewModel, a stateless `…Screen` draws the state.
 */
@Composable
fun BatteryRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BatteryViewModel = viewModel {
        BatteryViewModel(
            CanZeApplication.container.observeBattery,
            CanZeApplication.container.currentCar(),
            dispatchers = CanZeApplication.container.dispatchers,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BatteryEffect.OpenUri -> uriHandler.openUri(effect.url)
            }
        }
    }
    ConnectionScaffold(Screen.Battery.title, onBack, onBluetoothClick, modifier) {
        BatteryScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/**
 * `activity_battery.xml` / `activity_battery_spring.xml` 1:1: state of health and state of charge,
 * the info bar, cell voltages and module temperatures, the serial line, the debug line.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun BatteryScreen(
    state: BatteryState,
    onIntent: (BatteryIntent) -> Unit,
    debugText: String,
    modifier: Modifier = Modifier,
    pollFields: Boolean = true,
) {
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
            HealthAndChargeRow(
                pollFields,
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            HtmlInfoBar(
                R.string.help_QA,
                onLink = { onIntent(BatteryIntent.OpenLink(it)) },
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.tiny),
            )
            CellsAndTemperaturesRow(
                ObserveBatteryUseCase.cellVoltageSids(state.car),
                pollFields,
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            Text(
                state.serial,
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.tiny),
                color = CanzeTheme.colors.textSecondary,
                style = CanzeTheme.text.body,
                textAlign = TextAlign.Center,
            )
        }
        DebugLine(debugText)
    }
}

/** The upper row: state of health (label) and real / user state of charge (time plot). */
@Composable
private fun HealthAndChargeRow(pollFields: Boolean, modifier: Modifier = Modifier) {
    val soc = listOf(ObserveBatteryUseCase.REAL_SOC, ObserveBatteryUseCase.USER_SOC)
    val soh = listOf(ObserveBatteryUseCase.STATE_OF_HEALTH)
    Row(modifier) {
        CanzeWidget(
            WidgetSpec(
                widget = "Label", fieldSID = fields(soh, pollFields), text = stringResource(R.string.graph_SOH),
                axisMinY = "0", axisMaxY = "0", majorTicks = "0", minorTicks = "0",
                foregroundColor = CanzeTheme.colors.widgetForeground,
                backgroundColor = CanzeTheme.colors.widgetBackground,
                titleColor = CanzeTheme.colors.widgetForeground,
                intervals = intervals(soh, INTERVAL_SLOW),
            ),
            Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        CanzeWidget(
            WidgetSpec(
                widget = "Timeplot", fieldSID = fields(soc, pollFields), text = stringResource(R.string.graph_RealIndicatedSoc),
                axisMinY = "0", axisMaxY = "120", majorTicks = "10", minorTicks = "5",
                foregroundColor = CanzeTheme.colors.widgetForeground, backgroundColor = CanzeTheme.colors.widgetBackground,
                colorRanges = "[{'sid':'${ObserveBatteryUseCase.USER_SOC}','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':-40,'to':100}]",
                intervals = intervals(soc, INTERVAL_SOC),
            ),
            Modifier
                .padding(start = CanzeTheme.spacing.widget)
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

/** The lower row: cell voltages and module temperatures (plotters). */
@Composable
private fun CellsAndTemperaturesRow(cells: List<String>, pollFields: Boolean, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    val temperatures = ObserveBatteryUseCase.MODULE_TEMPERATURES
    Row(modifier) {
        CanzeWidget(
            WidgetSpec(
                widget = "Plotter", fieldSID = fields(cells, pollFields), text = stringResource(R.string.graph_CellVoltages),
                axisMinY = "3", axisMaxY = "5", majorTicks = "1", minorTicks = "0",
                foregroundColor = CanzeTheme.colors.widgetForeground,
                backgroundColor = CanzeTheme.colors.widgetBackground,
                titleColor = CanzeTheme.colors.widgetForeground,
                intervals = intervals(cells, INTERVAL_SLOW),
            ),
            Modifier
                .padding(bottom = spacing.widget)
                .weight(1f)
                .fillMaxHeight(),
        )
        CanzeWidget(
            WidgetSpec(
                widget = "Plotter", fieldSID = fields(temperatures, pollFields), text = stringResource(R.string.graph_ModuleTemperatures),
                axisMinY = "0", axisMaxY = "50", majorTicks = "10", minorTicks = "5", showValue = false,
                foregroundColor = CanzeTheme.colors.widgetForeground,
                backgroundColor = CanzeTheme.colors.widgetBackground,
                titleColor = CanzeTheme.colors.widgetForeground,
                intervals = intervals(temperatures, INTERVAL_SLOW),
            ),
            Modifier
                .padding(start = spacing.widget, bottom = spacing.widget)
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

/** The `custom:fieldSID` of a widget; null draws it without polling (screenshot tests). */
private fun fields(sids: List<String>, pollFields: Boolean) = if (pollFields) sids.joinToString(",") else null

/** The `custom:intervals` JSON of a widget: every field at [ms]. */
private fun intervals(sids: List<String>, ms: Int) = sids.joinToString(",", "{", "}") { "'$it':$ms" }

@PreviewAll
@Composable
private fun BatteryScreenPreview() = CanzePreview {
    BatteryScreen(
        state = BatteryState(car = Car.SPRING, serial = "Serial: VF100000000000000"),
        onIntent = {},
        debugText = "#Debug",
        pollFields = false,
    )
}
