package lu.fisch.canze.ui.climatech

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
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

/** The modern climate screen: the same [ClimaTechViewModel] as the classic one (with its plot lines), inside [ModernTheme]. */
@Composable
fun ModernClimaTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClimaTechViewModel = LocalResources.current.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            val car = container.currentCar()
            ClimaTechViewModel(
                container.observeClimaTech,
                car,
                ClimaStatusLists.load(resources, car),
                container.observeClimaPlots,
                history = container.storedHistory,
            )
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ClimaTech.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernClimaTechScreen(state, rememberDebugText())
    }
}

/**
 * The values of the classic table as tiles, two in a row, the compressor power and state (not on a
 * Spring) and the four temperatures of the last 10 minutes (the battery grey as on the classic plot), and the debug line. Scrolls (a Spring
 * has 19 values).
 */
@Composable
fun ModernClimaTechScreen(state: ClimaTechState, debugText: String, modifier: Modifier = Modifier) {
    val plots = state.plots
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            state.rows.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    pair.forEach { row -> ValueTile(stringResource(row.label), row.value, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (state.car != Car.SPRING) {
                PlotCard(
                    stringResource(R.string.label_IH_ClimCompPWRStatus),
                    listOf(
                        Line(stringResource(R.string.clima_legend_compressor_power), PlotSeries(plots.compressorPower, DataColors.consumption)),
                        Line(stringResource(R.string.clima_legend_compressor_on), PlotSeries(plots.compressorState, DataColors.warning, right = true)),
                    ),
                    plots.nowMs,
                    POWER_AXIS,
                    STATE_AXIS,
                )
            }
            PlotCard(
                stringResource(R.string.label_Temperatures),
                listOf(
                    Line(stringResource(R.string.clima_legend_outside), PlotSeries(plots.external, DataColors.energyIn)),
                    Line(stringResource(R.string.clima_legend_cabin), PlotSeries(plots.internal, DataColors.consumption)),
                    Line(stringResource(R.string.clima_legend_setpoint), PlotSeries(plots.setpoint, DataColors.warning)),
                    Line(stringResource(R.string.clima_legend_battery), PlotSeries(plots.battery, MaterialTheme.colorScheme.outline)),
                ),
                plots.nowMs,
                TEMPERATURE_AXIS,
            )
        }
        DebugLine(debugText)
    }
}

private class Line(val label: String, val series: PlotSeries)

@Composable
private fun PlotCard(title: String, lines: List<Line>, nowMs: Long, axis: PlotAxis, rightAxis: PlotAxis? = null) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (ClimaTechViewModel.PLOT_WINDOW_MS / MINUTE_MS).toInt()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING),
    ) {
        Text(title, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = lines.map { it.series.copy(label = it.label) },
            title = title,
            nowMs = nowMs,
            windowMs = ClimaTechViewModel.PLOT_WINDOW_MS,
            axis = axis,
            rightAxis = rightAxis,
            verticalLines = VERTICAL_LINES,
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            plotHeight = PLOT_HEIGHT,
        )
        FlowRow(
            Modifier.padding(top = TITLE_GAP),
            horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP),
            verticalArrangement = Arrangement.spacedBy(TITLE_GAP),
        ) {
            lines.forEach { PlotLegend(it.label, it.series.color, dashed = it.series.right) }
        }
    }
}

private const val MINUTE_MS = 60_000L
private const val VERTICAL_LINES = 5

/** The axes of the classic plots: 0 to 7000 W, -10 to 40 °C; the compressor state 0 to 2 on the right. */
private val POWER_AXIS = PlotAxis(0.0, 7000.0, listOf(0.0, 3500.0, 7000.0))
private val STATE_AXIS = PlotAxis(0.0, 2.0, listOf(0.0, 1.0, 2.0))
private val TEMPERATURE_AXIS = PlotAxis(-10.0, 40.0, listOf(-10.0, 0.0, 10.0, 20.0, 30.0, 40.0))
private val PLOT_HEIGHT = 160.dp
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val LEGEND_GAP = 16.dp

@PreviewAll
@Composable
private fun ModernClimaTechScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernClimaTechScreen(ClimaTechState(Car.ZOE_R90), debugText = "#Debug")
    }
}

@PreviewAll
@Composable
private fun ModernClimaTechScreenSpringPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernClimaTechScreen(ClimaTechState(Car.SPRING), debugText = "#Debug")
    }
}
