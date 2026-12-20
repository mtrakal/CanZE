package lu.fisch.canze.ui.range

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.range.ObserveRangeUseCase.Companion.AVAILABLE_ENERGY
import lu.fisch.canze.domain.range.ObserveRangeUseCase.Companion.INTERVAL_PLOT
import lu.fisch.canze.domain.range.ObserveRangeUseCase.Companion.RANGE_ESTIMATE
import lu.fisch.canze.ui.components.CanzeSeekBar
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.toWidgetHex

/** The range screen (was `RangeActivity`). */
@Composable
fun RangeRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RangeViewModel = viewModel {
        RangeViewModel(CanZeApplication.container.observeRange, CanZeApplication.container.rangeLoss, dispatchers = CanZeApplication.container.dispatchers)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Range.title, onBack, onBluetoothClick, modifier) {
        RangeScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/**
 * `activity_range.xml` 1:1: the car's and CanZE's range (their `textAlignment="center"` has no
 * effect, the values stay at the start), the driving style loss seek bar, the range / energy time
 * plot and the debug line.
 *
 * [pollFields] false draws the widget without registering its fields (screenshot tests).
 */
@Composable
fun RangeScreen(
    state: RangeState,
    onIntent: (RangeIntent) -> Unit,
    debugText: String,
    modifier: Modifier = Modifier,
    pollFields: Boolean = true,
) {
    val text = CanzeTheme.text
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        ViewText(stringResource(R.string.label_RangeRemaining), Modifier.fillMaxWidth(), style = text.value)
        ViewText(state.carRange, Modifier.fillMaxWidth(), style = text.valueLarger)
        ViewText(stringResource(R.string.label_RangeRemainingCanZE), Modifier.fillMaxWidth(), style = text.value)
        ViewText(state.canzeRange, Modifier.fillMaxWidth(), style = text.valueLarger)
        ViewText(stringResource(R.string.label_EstimatedDrivingStyleLoss), style = text.medium)
        LossBar(
            state,
            onIntent,
            Modifier
                .fillMaxWidth()
                .padding(bottom = CanzeTheme.spacing.widget),
        )
        RangePlot(
            pollFields,
            Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        DebugLine(debugText)
    }
}

/** The loss seek bar with its value (18sp bold) in the middle. */
@Composable
private fun LossBar(state: RangeState, onIntent: (RangeIntent) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        CanzeSeekBar(
            progress = state.lossProgress,
            max = RangeViewModel.LOSS_PROGRESS_MAX,
            onProgressChange = { onIntent(RangeIntent.SetLoss(it)) },
        )
        ViewText(
            state.lossText,
            Modifier.align(Alignment.Center),
            style = CanzeTheme.text.medium.copy(fontWeight = FontWeight.Bold),
        )
    }
}

/** Range (km) and available energy (kWh, dotted on the right axis) over time. */
@Composable
private fun RangePlot(pollFields: Boolean, modifier: Modifier = Modifier) {
    val sids = listOf(RANGE_ESTIMATE, AVAILABLE_ENERGY)
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = if (pollFields) sids.joinToString(",") else null,
            text = stringResource(R.string.graph_DistanceEnergy),
            axisMinY = "0", axisMaxY = "180,64:320,128:320", axisMinYAlt = "0", axisMaxYAlt = "30",
            majorTicks = "20", minorTicks = "10",
            colorRanges = "[{'sid':'$AVAILABLE_ENERGY','color':'${CanzeTheme.colors.widgetForeground.toWidgetHex()}','from':-40,'to':100}]",
            options = "{'$AVAILABLE_ENERGY':'alt,dot'}",
            intervals = sids.joinToString(",", "{", "}") { "'$it':$INTERVAL_PLOT" },
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

private const val PREVIEW_PROGRESS = 60

@PreviewAll
@Composable
private fun RangeScreenPreview() = CanzePreview {
    RangeScreen(
        state = RangeState(
            carRange = "123.4",
            canzeRange = "98.0 - 110.5 - 130.2",
            lossProgress = PREVIEW_PROGRESS,
            lossText = "10%",
        ),
        onIntent = {},
        debugText = "#Debug",
        pollFields = false,
    )
}
