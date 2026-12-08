package lu.fisch.canze.ui.summary

import androidx.annotation.StringRes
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
import lu.fisch.canze.domain.summary.SummaryItem
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The summary screen (was `SummaryActivity`). */
@Composable
fun SummaryRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SummaryViewModel = viewModel {
        SummaryViewModel(CanZeApplication.container.observeSummary, CanZeApplication.container.milesMode())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Summary.title, onBack, onBluetoothClick, modifier) {
        SummaryScreen(state, rememberDebugText())
    }
}

/**
 * `activity_summary.xml` with the rows `SummaryActivity` adds: label (16sp) stretched, value
 * (20sp, 16dp start padding) at the end, 4dp above and below each row; the debug line.
 */
@Composable
fun SummaryScreen(state: SummaryState, debugText: String, modifier: Modifier = Modifier) {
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
            for (row in state.rows) {
                SummaryTableRow(row)
            }
        }
        DebugLine(debugText)
    }
}

/** A row as `SummaryActivity.addRow` builds it: label stretched, value at the end. */
@Composable
private fun SummaryTableRow(row: SummaryRow, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = spacing.small),
    ) {
        // a TableRow aligns its cells by their baseline
        ViewText(
            stringResource(row.item.label),
            Modifier
                .weight(1f)
                .alignByBaseline(),
            style = CanzeTheme.text.label,
        )
        ViewText(
            row.value,
            Modifier
                .padding(start = spacing.edge)
                .alignByBaseline(),
            style = CanzeTheme.text.large,
            textAlign = TextAlign.End,
        )
    }
}

/** The row labels of `SummaryActivity`. */
@get:StringRes
internal val SummaryItem.label: Int
    get() = when (this) {
        SummaryItem.USER_SOC -> R.string.label_UserSOC
        SummaryItem.REAL_SOC -> R.string.label_RealSoC
        SummaryItem.HV_SOC -> R.string.label_HVSoC
        SummaryItem.AVAILABLE_ENERGY -> R.string.label_AvEner
        SummaryItem.RANGE -> R.string.label_Range
        SummaryItem.STATE_OF_HEALTH -> R.string.label_SOH
        SummaryItem.HV_TEMPERATURE -> R.string.label_HvTemp
        SummaryItem.SPEED -> R.string.label_Speed
        SummaryItem.DC_POWER -> R.string.label_DcPwr
        SummaryItem.TRIP_DISTANCE -> R.string.label_TripDistance
        SummaryItem.TRIP_ENERGY -> R.string.label_TripEnergy
        SummaryItem.TRIP_CONSUMPTION -> R.string.label_TripConsumption
        SummaryItem.ODOMETER -> R.string.label_Odometer
        SummaryItem.OUTSIDE_TEMPERATURE -> R.string.label_OutsideTemp
    }

@PreviewAll
@Composable
private fun SummaryScreenPreview() = CanzePreview {
    SummaryScreen(
        state = SummaryState(
            listOf(
                SummaryRow(SummaryItem.USER_SOC, "64.5"),
                SummaryRow(SummaryItem.RANGE, "152.0 km"),
                SummaryRow(SummaryItem.STATE_OF_HEALTH, "93.0"),
                SummaryRow(SummaryItem.SPEED),
                SummaryRow(SummaryItem.TRIP_CONSUMPTION, "14.8 kWh/100 km"),
                SummaryRow(SummaryItem.ODOMETER, "23456 km"),
            ),
        ),
        debugText = "#Debug",
    )
}
