package lu.fisch.canze.ui.auxbatt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.PlotAxis
import lu.fisch.canze.ui.modern.PlotLegend
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern 12 V battery screen: the same [AuxBattViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernAuxBattTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuxBattViewModel = LocalResources.current.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            AuxBattViewModel(
                container.observeAuxBatt,
                AuxBattStatusLists.load(resources, container.currentCar()),
                history = container.storedHistory,
                dispatchers = container.dispatchers,
            )
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.AuxBattTech.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernAuxBattScreen(state, rememberDebugText())
    }
}

/**
 * The 12 V voltage and the vehicle state in a hero card, the other values of the classic table as
 * tiles, the voltage (9 to 15 V) and the vehicle state (dashed, right axis 0 to 7) of the last 30
 * minutes and the debug line.
 */
@Composable
fun ModernAuxBattScreen(state: AuxBattState, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(scheme.primaryContainer, ModernShapeTokens.hero)
                .padding(HERO_PADDING),
        ) {
            Text(stringResource(R.string.label_12V), style = type.label, color = scheme.onPrimaryContainer)
            Text(state.voltage, style = type.heroValue, color = scheme.onPrimaryContainer, maxLines = 1)
            Spacer(Modifier.height(GAP))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.label_vehiclestate), Modifier.weight(1f), style = type.label, color = scheme.onPrimaryContainer)
                Text(state.vehicleState, style = type.cardTitle, color = scheme.onPrimaryContainer, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            ValueTile(stringResource(R.string.label_12A), state.current, Modifier.weight(1f))
            ValueTile(stringResource(R.string.label_DcLoad), state.dcDcLoad, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            ValueTile(stringResource(R.string.label_VoltageLoad), state.voltageUnderLoad, Modifier.weight(1f))
            ValueTile(stringResource(R.string.label_CurrentLoad), state.currentUnderLoad, Modifier.weight(1f))
        }
        ValueTile(stringResource(R.string.label_AuxStatus), state.auxStatus, Modifier.fillMaxWidth())
        VoltagePlotCard(state, Modifier.weight(1f))
        DebugLine(debugText)
    }
}

/** Voltage on the classic 9 to 15 V axis, the vehicle state index dashed on the right. */
@Composable
private fun VoltagePlotCard(state: AuxBattState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (AuxBattViewModel.HISTORY_MS / MINUTE_MS).toInt()
    Column(
        modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainer, ModernShapeTokens.card)
            .padding(CARD_PADDING),
    ) {
        Text(stringResource(R.string.graph_VoltageState), style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(
                PlotSeries(state.voltageHistory, DataColors.consumption, label = stringResource(R.string.auxbatt_legend_voltage)),
                PlotSeries(state.stateHistory, DataColors.warning, right = true, label = stringResource(R.string.label_vehiclestate)),
            ),
            title = stringResource(R.string.graph_VoltageState),
            nowMs = state.nowMs,
            windowMs = AuxBattViewModel.HISTORY_MS,
            axis = VOLTAGE_AXIS,
            rightAxis = STATE_AXIS,
            verticalLines = VERTICAL_LINES,
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            modifier = Modifier.weight(1f),
            plotHeight = Dp.Unspecified,
        )
        Row(Modifier.padding(top = TITLE_GAP), horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP)) {
            PlotLegend(stringResource(R.string.auxbatt_legend_voltage), DataColors.consumption, dashed = false)
            PlotLegend(stringResource(R.string.label_vehiclestate), DataColors.warning, dashed = true)
        }
    }
}

private const val MINUTE_MS = 60_000L
private const val VERTICAL_LINES = 5

/** `axisMinY` / `axisMaxY` of the classic plot, a tick every volt. */
private val VOLTAGE_AXIS = PlotAxis(9.0, 15.0, (9..15).map { it.toDouble() })

/** The vehicle states 0..7 the classic plot coloured. */
private val STATE_AXIS = PlotAxis(0.0, 7.0, listOf(0.0, 7.0))
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 20.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val LEGEND_GAP = 16.dp

@PreviewAll
@Composable
private fun ModernAuxBattScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernAuxBattScreen(
            AuxBattState(voltage = "12.6", current = "3.1", dcDcLoad = "40.0", vehicleState = "Driving", auxStatus = "None"),
            debugText = "#Debug",
        )
    }
}
