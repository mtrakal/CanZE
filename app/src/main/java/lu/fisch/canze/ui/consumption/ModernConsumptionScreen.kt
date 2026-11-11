package lu.fisch.canze.ui.consumption

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.consumption.ConsumptionPlotValues
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.driving.BarCard
import lu.fisch.canze.ui.driving.TorqueBars
import lu.fisch.canze.ui.modern.PlotAxis
import lu.fisch.canze.ui.modern.PlotPoints
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern consumption screen (canvas export 3.5): the [ConsumptionViewModel] with its plot lines, inside [ModernTheme]. */
@Composable
fun ModernConsumptionRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConsumptionViewModel = viewModel {
        val container = CanZeApplication.container
        ConsumptionViewModel(container.observeConsumption, container.currentCar(), container.milesMode(), container.observeConsumptionPlots)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Consumption.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernConsumptionScreen(state, rememberDebugText())
    }
}

/**
 * The wheel torque (braking, braking aim and accelerating bars) and the instant consumption
 * (regeneration and consumption bars) as on the classic screen, then the power / SOC, speed / consumption and (not on
 * a ZOE phase 2) range delta / range plots of the last 10 minutes sharing the height, and the debug
 * line. The right axis line of each plot is dashed.
 */
@Composable
fun ModernConsumptionScreen(state: ConsumptionState, debugText: String, modifier: Modifier = Modifier) {
    val axes = ConsumptionAxes.of(state.car, state.milesMode)
    val plots = state.plots
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        BarCard(
            stringResource(R.string.label_wheel_torque),
            state.wheelTorque?.let { "$it ${ConsumptionViewModel.TORQUE_UNIT}" } ?: DASH,
        ) {
            TorqueBars(state.brakeTorque, state.maxBrakeTorque, state.accelTorque)
        }
        val (consumption, unit) = consumptionValue(state.instantConsumption)
        BarCard(stringResource(R.string.label_InstantConsumption), consumption + unit) {
            val max = if (state.milesMode) CONSUMPTION_MAX_MILES else CONSUMPTION_MAX
            Row(Modifier.fillMaxWidth()) {
                CanzeProgressBar(state.consumptionNegative, max, BarStyle.DECEL, Modifier.weight(1f), height = BAR_HEIGHT)
                CanzeProgressBar(state.consumptionPositive, max, BarStyle.ACCEL, Modifier.weight(1f), height = BAR_HEIGHT)
            }
        }
        PlotCard(
            stringResource(R.string.graph_PowerSoc),
            PlotLine(stringResource(R.string.consumption_legend_power), plots.power, DataColors.consumption, axes.power),
            PlotLine(stringResource(R.string.consumption_legend_soc), plots.soc, DataColors.energyIn, axes.soc),
            plots.nowMs,
            Modifier.weight(1f),
        )
        PlotCard(
            stringResource(R.string.graph_SpeedConsumption),
            PlotLine(stringResource(R.string.consumption_legend_speed), plots.speed, DataColors.consumption, axes.speed),
            PlotLine(stringResource(R.string.consumption_legend_consumption), plots.consumption, DataColors.warning, axes.consumption),
            plots.nowMs,
            Modifier.weight(1f),
        )
        if (state.showRangePlot) {
            PlotCard(
                stringResource(R.string.graph_DeltaRange),
                PlotLine(stringResource(R.string.consumption_legend_delta), plots.rangeDelta, DataColors.warning, axes.rangeDelta),
                PlotLine(stringResource(R.string.consumption_legend_range), plots.range, DataColors.consumption, axes.range),
                plots.nowMs,
                Modifier.weight(1f),
            )
        }
        DebugLine(debugText)
    }
}

/** One line of a plot card with its legend label and axis. */
private class PlotLine(val label: String, val points: PlotPoints, val color: Color, val axis: PlotAxis)

/** A card with [title], the plot of [left] (solid) and [right] (dashed, right axis) and the legend under it. */
@Composable
private fun PlotCard(title: String, left: PlotLine, right: PlotLine, nowMs: Long, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (ConsumptionViewModel.PLOT_WINDOW_MS / MINUTE_MS).toInt()
    Column(
        modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING),
    ) {
        Text(title, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(PlotSeries(left.points, left.color), PlotSeries(right.points, right.color, right = true)),
            nowMs = nowMs,
            windowMs = ConsumptionViewModel.PLOT_WINDOW_MS,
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
        Row(Modifier.padding(top = TITLE_GAP), horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP)) {
            Legend(left.label, left.color, dashed = false)
            Legend(right.label, right.color, dashed = true)
        }
    }
}

/** A short line (dashed for the right axis) and the label. */
@Composable
private fun Legend(label: String, color: Color, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(LEGEND_LINE, LEGEND_STROKE)) {
            val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(LEGEND_DASH.toPx(), LEGEND_DASH.toPx())) else null
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, pathEffect = dash)
        }
        Spacer(Modifier.width(LEGEND_LABEL_GAP))
        Text(label, style = ModernTheme.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** The instant consumption card: value and unit ("-" without a value, mi/kWh in miles mode). */
@Composable
@ReadOnlyComposable
private fun consumptionValue(text: InstantConsumptionText): Pair<String, String> = when (text) {
    InstantConsumptionText.Initial, InstantConsumptionText.None -> DASH to ""

    is InstantConsumptionText.PerDistance -> "${text.value}" to " ${text.unit}"

    is InstantConsumptionText.DistancePerEnergy ->
        String.format(LocalConfiguration.current.locales[0], "%.2f", text.value) to stringResource(R.string.unit_ConsumptionMiAlt)
}

private const val DASH = "-"
private const val MINUTE_MS = 60_000L
private const val VERTICAL_LINES = 5

/** `android:max` of the classic instant consumption bars (kWh/100 km; 100 mi in miles mode). */
private const val CONSUMPTION_MAX = 150
private const val CONSUMPTION_MAX_MILES = 240
private val BAR_HEIGHT = 12.dp
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val LEGEND_GAP = 16.dp
private val LEGEND_LINE = 16.dp
private val LEGEND_STROKE = 2.5.dp
private val LEGEND_DASH = 4.dp
private val LEGEND_LABEL_GAP = 6.dp

@PreviewAll
@Composable
private fun ModernConsumptionScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernConsumptionScreen(
            state = ConsumptionState(
                car = Car.ZOE_R90,
                milesMode = false,
                accelTorque = 210,
                wheelTorque = 210,
                maxBrakeTorque = 600,
                consumptionPositive = 16,
                instantConsumption = InstantConsumptionText.PerDistance(16, ConsumptionViewModel.CONSUMPTION_UNIT),
                plots = (0..40).fold(ConsumptionPlots()) { plots, i ->
                    plots.next(ConsumptionPlotValues(power = 20.0 - (i % 8) * 5, soc = 72.0, speed = 50.0 + i, consumption = 15.0), now = i * 15_000L)
                },
            ),
            debugText = "#Debug",
        )
    }
}
