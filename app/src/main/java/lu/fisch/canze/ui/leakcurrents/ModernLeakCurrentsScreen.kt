package lu.fisch.canze.ui.leakcurrents

import androidx.annotation.StringRes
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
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

/** The modern leak currents screen: the same [LeakCurrentsViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernLeakCurrentsRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LeakCurrentsViewModel = viewModel {
        val container = CanZeApplication.container
        LeakCurrentsViewModel(container.observeLeakCurrents, history = container.storedHistory)
    },
) {
    // collected so the fields are polled (and the BCB kept awake) while the screen is visible
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.LeakCurrents.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernLeakCurrentsScreen(state, rememberDebugText())
    }
}

/** The four leak currents (DC, LF, HF, EHF) of the last 10 minutes, each a card with its last value, and the debug line. */
@Composable
fun ModernLeakCurrentsScreen(state: LeakCurrentsState, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        val cardModifier = Modifier.weight(1f)
        CurrentCard(R.string.label_LeakCurrentDc, state.dc, DC_AXIS, state.nowMs, cardModifier)
        CurrentCard(R.string.label_LeakCurrentLf, state.lowFrequency, LF_AXIS, state.nowMs, cardModifier)
        CurrentCard(R.string.label_LeakCurrentHf, state.highFrequency, HF_AXIS, state.nowMs, cardModifier)
        CurrentCard(R.string.label_LeakCurrentEhf, state.extraHighFrequency, EHF_AXIS, state.nowMs, cardModifier)
        DebugLine(debugText)
    }
}

/** A plot card: the title with the last value (mA) right of it, the line on the classic axis. */
@Composable
private fun CurrentCard(@StringRes title: Int, points: PlotPoints, axis: PlotAxis, nowMs: Long, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (LeakCurrentsViewModel.HISTORY_MS / MINUTE_MS).toInt()
    Column(
        modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(title),
                Modifier.weight(1f),
                style = ModernTheme.type.cardTitle,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(lastValue(points), style = ModernTheme.type.valueChipCompact, color = scheme.onSurface, maxLines = 1)
        }
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(PlotSeries(points, DataColors.consumption)),
            title = stringResource(title),
            nowMs = nowMs,
            windowMs = LeakCurrentsViewModel.HISTORY_MS,
            axis = axis,
            verticalLines = VERTICAL_LINES,
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            modifier = Modifier.weight(1f),
            plotHeight = Dp.Unspecified,
        )
    }
}

/** The newest value with one decimal, "-" before one came. */
private fun lastValue(points: PlotPoints): String = points.lastOrNull()?.let { String.format(Locale.getDefault(), "%.1f", it.second) } ?: "-"

/** 0 to [max] with a label at 0, the middle and the top (the plots are short). */
private fun axis(max: Double) = PlotAxis(0.0, max, listOf(0.0, max / 2, max))

/** The ranges of the classic plots (`custom:axisMaxY`). */
private val DC_AXIS = axis(5.0)
private val LF_AXIS = axis(10.0)
private val HF_AXIS = axis(500.0)
private val EHF_AXIS = axis(200.0)
private const val MINUTE_MS = 60_000L
private const val VERTICAL_LINES = 5
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val TITLE_GAP = 4.dp

@PreviewAll
@Composable
private fun ModernLeakCurrentsScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernLeakCurrentsScreen(
            LeakCurrentsState(dc = (0..20).map { it * 30_000L to 1.2 }, nowMs = 600_000L),
            debugText = "#Debug",
        )
    }
}
