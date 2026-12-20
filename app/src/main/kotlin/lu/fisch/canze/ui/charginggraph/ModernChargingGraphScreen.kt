package lu.fisch.canze.ui.charginggraph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.range.growingAxis
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern charging graphs: the same [ChargingGraphViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernChargingGraphRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingGraphViewModel = viewModel {
        val container = CanZeApplication.container
        ChargingGraphViewModel(container.observeChargingGraph, history = container.storedHistory, dispatchers = container.dispatchers)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ChargingGraph.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernChargingGraphScreen(state.plots, rememberDebugText())
    }
}

/**
 * The three plots of the classic screen over the last two hours (pilot current and AC power,
 * maximum and DC charging power, available energy and battery temperature; the second line dashed
 * on the right axis), each a card filling a third of the screen, and the debug line.
 */
@Composable
fun ModernChargingGraphScreen(plots: ChargingGraphPlots, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val powers = power(plots.maxChargingPower + plots.dcChargingPower)
    val energy = growingAxis(top(plots.availableEnergy), ENERGY_TOP, ENERGY_STEP)
    Column(
        modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        PlotCard(
            stringResource(R.string.graph_PilotPower),
            Line(stringResource(R.string.label_max_pilot), plots.pilotCurrent, scheme.primary, PILOT_AXIS),
            Line(stringResource(R.string.label_ACPower), plots.chargingPower, DataColors.energyIn, power(plots.chargingPower)),
            plots.nowMs,
            Modifier.weight(1f),
        )
        PlotCard(
            stringResource(R.string.graph_MaxRealChPwr),
            Line(stringResource(R.string.label_max_charge), plots.maxChargingPower, DataColors.warning, powers),
            Line(stringResource(R.string.label_DcPwr), plots.dcChargingPower, DataColors.energyIn, powers),
            plots.nowMs,
            Modifier.weight(1f),
        )
        PlotCard(
            stringResource(R.string.graph_EnergyTemperature),
            Line(stringResource(R.string.label_AvEner), plots.availableEnergy, DataColors.consumption, energy),
            Line(stringResource(R.string.label_BatteryTemperature), plots.batteryTemperature, DataColors.warning, TEMPERATURE_AXIS),
            plots.nowMs,
            Modifier.weight(1f),
        )
        DebugLine(debugText)
    }
}

@Immutable
private class Line(val label: String, val points: PlotPoints, val color: Color, val axis: PlotAxis)

@Composable
private fun PlotCard(title: String, left: Line, right: Line, nowMs: Long, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (ChargingGraphViewModel.HISTORY_MS / MINUTE_MS).toInt()
    Column(
        modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainer, ModernShapeTokens.card)
            .padding(CARD_PADDING),
    ) {
        Text(title, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(PlotSeries(left.points, left.color, label = left.label), PlotSeries(right.points, right.color, right = true, label = right.label)),
            title = title,
            nowMs = nowMs,
            windowMs = ChargingGraphViewModel.HISTORY_MS,
            axis = left.axis,
            rightAxis = right.axis,
            verticalLines = VERTICAL_LINES,
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            modifier = Modifier.weight(1f),
            plotHeight = Dp.Unspecified,
        )
        FlowRow(Modifier.padding(top = TITLE_GAP), horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP)) {
            PlotLegend(left.label, left.color, dashed = false)
            PlotLegend(right.label, right.color, dashed = true)
        }
    }
}

/** A kW axis from 0 that grows with the highest value (at least 0 to 20 kW). */
private fun power(points: PlotPoints): PlotAxis = growingAxis(top(points), POWER_TOP, POWER_STEP)

private fun top(points: PlotPoints): Double = points.maxOfOrNull { it.second } ?: 0.0

private const val MINUTE_MS = 60_000L
private const val VERTICAL_LINES = 4
private const val POWER_TOP = 20.0
private const val POWER_STEP = 5.0
private const val ENERGY_TOP = 40.0
private const val ENERGY_STEP = 5.0

/** The classic scales: pilot 0 to 64 A, temperature 0 to 40 °C. */
private val PILOT_AXIS = PlotAxis(0.0, 64.0, listOf(0.0, 16.0, 32.0, 48.0, 64.0))
private val TEMPERATURE_AXIS = PlotAxis(0.0, 40.0, listOf(0.0, 10.0, 20.0, 30.0, 40.0))
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val LEGEND_GAP = 16.dp

@PreviewAll
@Composable
private fun ModernChargingGraphScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernChargingGraphScreen(ChargingGraphPlots(), debugText = "#Debug")
    }
}
