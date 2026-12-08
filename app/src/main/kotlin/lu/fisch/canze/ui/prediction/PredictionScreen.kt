package lu.fisch.canze.ui.prediction

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.prediction.ChargingPredictor
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The charging prediction screen (was `PredictionActivity`). */
@Composable
fun PredictionRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PredictionViewModel = viewModel {
        val container = CanZeApplication.container
        PredictionViewModel(container.observePrediction, ChargingPredictor(container.currentCar()))
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Prediction.title, onBack, onBluetoothClick, modifier) {
        PredictionScreen(state, rememberDebugText())
    }
}

/**
 * `activity_prediction.xml` 1:1: the prediction table (duration, state of charge, range, DC power
 * every 10th tick), the state at this moment, the debug line.
 */
@Composable
fun PredictionScreen(state: PredictionState, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            PredictionTable(state.rows)
            CurrentState(state)
        }
        DebugLine(debugText)
    }
}

/** "Charging prediction": the header row and a row per 10 ticks. */
@Composable
private fun PredictionTable(rows: List<PredictionTableRow>, modifier: Modifier = Modifier) {
    Column(modifier) {
        ViewText(stringResource(R.string.label_ChargingPrediction), Modifier.fillMaxWidth(), style = CanzeTheme.text.bodyBold)
        TableLine(
            stringResource(R.string.label_Duration),
            stringResource(R.string.label_Soc),
            stringResource(R.string.label_Range),
            stringResource(R.string.label_DcPower),
        )
        for (row in rows) {
            TableLine(row.time, row.stateOfCharge, row.range, row.dcPower)
        }
    }
}

/** A `TableRow` of four cells (weights 0.3, 0.2, 0.2, 0.2), the numbers at the end. */
@Composable
private fun TableLine(time: String, stateOfCharge: String, range: String, dcPower: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        ViewText(time, Modifier.weight(TIME_WEIGHT))
        ViewText(stateOfCharge, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
        ViewText(range, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
        ViewText(dcPower, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
    }
}

/** "State at this moment": battery temperature, AC power, state of charge. */
@Composable
private fun CurrentState(state: PredictionState, modifier: Modifier = Modifier) {
    Column(modifier) {
        ViewText(
            stringResource(R.string.label_StateAtThisMoment),
            Modifier.padding(top = CanzeTheme.spacing.medium),
            style = CanzeTheme.text.bodyBold,
        )
        StateLine(stringResource(R.string.label_BatteryTemperature), state.batteryTemperature)
        StateLine(stringResource(R.string.label_ACPower), state.acPower)
        StateLine(stringResource(R.string.label_StateOfCharge), state.stateOfCharge)
    }
}

/** A `TableRow` with a label (weight 0.7) and its value at the end (weight 0.3). */
@Composable
private fun StateLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        ViewText(label, Modifier.weight(STATE_LABEL_WEIGHT))
        ViewText(value, Modifier.weight(STATE_VALUE_WEIGHT), textAlign = TextAlign.End)
    }
}

/** `layout_weight`s of the table cells. */
private const val TIME_WEIGHT = 0.3f
private const val VALUE_WEIGHT = 0.2f
private const val STATE_LABEL_WEIGHT = 0.7f
private const val STATE_VALUE_WEIGHT = 0.3f

@PreviewAll
@Composable
private fun PredictionScreenPreview() = CanzePreview {
    PredictionScreen(
        state = PredictionState(
            rows = List(PredictionState.ROWS) {
                PredictionTableRow(PredictionViewModel.formatTime((it + 1) * 1_800), "${50 + 5 * it}", "${150 + 15 * it}", "21.5")
            },
            batteryTemperature = "18°C",
            acPower = "22 kW",
            stateOfCharge = "45%",
        ),
        debugText = "#Debug",
    )
}
