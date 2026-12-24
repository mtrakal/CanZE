package lu.fisch.canze.ui.range

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.ceil
import kotlin.math.roundToInt
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.HoistedSlider
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.PlotAxis
import lu.fisch.canze.ui.modern.PlotLegend
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern range screen: the same [RangeViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernRangeRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RangeViewModel = viewModel {
        RangeViewModel(
            CanZeApplication.container.observeRange,
            CanZeApplication.container.rangeLoss,
            history = CanZeApplication.container.storedHistory,
            dispatchers = CanZeApplication.container.dispatchers,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Range.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernRangeScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/**
 * The car's range in a hero card with CanZE's (worst - average with loss - best) under it, the
 * driving style loss slider (stored), the range and available energy of the last 30 minutes (energy
 * dashed on the right axis) and the debug line.
 */
@Composable
fun ModernRangeScreen(state: RangeState, onIntent: (RangeIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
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
            Text(label(R.string.label_RangeRemaining), style = type.label, color = scheme.onPrimaryContainer)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(state.carRange, Modifier.alignByBaseline(), style = type.heroValue, color = scheme.onPrimaryContainer, maxLines = 1)
                Text(stringResource(R.string.unit_Km), Modifier.alignByBaseline(), style = type.body, color = scheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(GAP))
            Text(label(R.string.label_RangeRemainingCanZE), style = type.label, color = scheme.onPrimaryContainer)
            Text(state.canzeRange, style = type.valueChip, color = scheme.onPrimaryContainer, maxLines = 1)
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label(R.string.label_EstimatedDrivingStyleLoss), Modifier.weight(1f), style = type.label, color = scheme.onSurfaceVariant)
                Text(state.lossText, style = type.valueChip, color = scheme.onSurface)
            }
            HoistedSlider(
                value = state.lossProgress.toFloat(),
                onValueChange = { onIntent(RangeIntent.SetLoss(it.roundToInt())) },
                modifier = Modifier.testTag(LOSS_SLIDER_TAG),
                valueRange = 0f..RangeViewModel.LOSS_PROGRESS_MAX.toFloat(),
            )
        }
        RangePlotCard(state.history, Modifier.weight(1f))
        DebugLine(debugText)
    }
}

/** A surfaceContainer card of this screen. */
@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, ModernShapeTokens.card)
            .padding(CARD_PADDING),
    ) {
        content()
    }
}

/** Range (left axis) and available energy (dashed, right axis); both axes grow with the values. */
@Composable
private fun RangePlotCard(history: RangeHistory, modifier: Modifier = Modifier) {
    val minutes = (RangeViewModel.HISTORY_MS / MINUTE_MS).toInt()
    Card(modifier) {
        Text(stringResource(R.string.graph_DistanceEnergy), style = ModernTheme.type.cardTitle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(
                PlotSeries(history.range, DataColors.consumption, label = stringResource(R.string.consumption_legend_range)),
                PlotSeries(history.energy, DataColors.energyIn, right = true, label = stringResource(R.string.range_legend_energy)),
            ),
            title = stringResource(R.string.graph_DistanceEnergy),
            nowMs = history.nowMs,
            windowMs = RangeViewModel.HISTORY_MS,
            axis = growingAxis(history.range.maxOfOrNull { it.second } ?: 0.0, RANGE_MIN_TOP_KM, RANGE_STEP_KM),
            rightAxis = growingAxis(history.energy.maxOfOrNull { it.second } ?: 0.0, ENERGY_MIN_TOP_KWH, ENERGY_STEP_KWH),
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
            PlotLegend(stringResource(R.string.consumption_legend_range), DataColors.consumption, dashed = false)
            PlotLegend(stringResource(R.string.range_legend_energy), DataColors.energyIn, dashed = true)
        }
    }
}

/** A classic label without its trailing colon. */
@Composable
@ReadOnlyComposable
private fun label(id: Int): String = stringResource(id).trim().removeSuffix(":")

/** 0 up to [minTop] (the classic axis), or up to the next multiple of four [step]s that holds [max]. */
internal fun growingAxis(max: Double, minTop: Double, step: Double): PlotAxis {
    val quarter = maxOf(minTop / STEPS, ceil(max / STEPS / step) * step)
    return PlotAxis(0.0, quarter * STEPS, (0..STEPS).map { it * quarter })
}

internal const val LOSS_SLIDER_TAG = "lossSlider"
private const val MINUTE_MS = 60_000L
private const val STEPS = 4
private const val VERTICAL_LINES = 5
private const val RANGE_MIN_TOP_KM = 160.0
private const val RANGE_STEP_KM = 10.0
private const val ENERGY_MIN_TOP_KWH = 40.0
private const val ENERGY_STEP_KWH = 5.0
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 20.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val LEGEND_GAP = 16.dp

@PreviewAll
@Composable
private fun ModernRangeScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernRangeScreen(
            state = RangeState(carRange = "123.4", canzeRange = "98.0 - 110.5 - 130.2", lossProgress = 60, lossText = "10%"),
            onIntent = {},
            debugText = "#Debug",
        )
    }
}
