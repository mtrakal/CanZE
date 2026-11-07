package lu.fisch.canze.ui.charging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TableCell
import lu.fisch.canze.ui.components.TableRowSpec
import lu.fisch.canze.ui.components.ViewTable
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The charging history screen (was `ChargingHistActivity`). */
@Composable
fun ChargingHistRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingHistViewModel = LocalContext.current.resources.let { resources ->
        viewModel {
            ChargingHistViewModel(
                CanZeApplication.container.observeChargingHistory,
                endStatuses = resources.getStringArray(R.array.list_ChargingHistEnd).toList(),
                types = resources.getStringArray(R.array.list_ChargingHistTyp).toList(),
            )
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingHist.title, onBack, onBluetoothClick, modifier) {
        ChargingHistScreen(state, rememberDebugText())
    }
}

/**
 * `activity_charginghist.xml` 1:1: the table of the last ten sessions (columns as wide as their
 * content plus an equal share of the rest), the summary table and the debug line.
 */
@Composable
fun ChargingHistScreen(state: ChargingHistState, debugText: String, modifier: Modifier = Modifier) {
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
            SectionHeader(R.string.header_ChargingHistory, Modifier.fillMaxWidth(), first = true)
            SessionTable(state.sessions)
            SectionHeader(R.string.header_ChargeSummary)
            ViewTable(
                listOf(
                    summaryRow(stringResource(R.string.label_TotKwh), state.totalKwh),
                    summaryRow(stringResource(R.string.label_TotKwhRegen), state.regenKwh),
                    summaryRow(stringResource(R.string.label_CountFull), state.fullCharges),
                    summaryRow(stringResource(R.string.label_CountPartial), state.partialCharges),
                ),
            )
        }
        DebugLine(debugText)
    }
}

/** The column titles and one row per session. */
@Composable
private fun SessionTable(sessions: List<ChargingSessionTexts>) {
    val titles = listOf(
        R.string.label_distance,
        R.string.label_EndOfChargeStatus,
        R.string.label_TypeOfCharge,
        R.string.label_EndSoc,
        R.string.label_EndBatteryTemp,
        R.string.label_HistDuration,
    ).map { stringResource(it) }
    ViewTable(
        listOf(sessionRow(titles)) +
            sessions.map { sessionRow(listOf(it.odometer, it.endStatus, it.type, it.endSoc, it.endTemperature, it.duration)) },
    )
}

/** Six cells of `layout_weight="1"`. */
private fun sessionRow(texts: List<String>) = TableRowSpec(texts.map { TableCell(it, weight = 1f) })

/** Label weight 2, value weight 1 right aligned. */
private fun summaryRow(label: String, value: String) = TableRowSpec(
    listOf(TableCell(label, weight = SUMMARY_LABEL_WEIGHT), TableCell(value, weight = 1f, gravity = Alignment.TopEnd)),
)

private const val SUMMARY_LABEL_WEIGHT = 2f

@PreviewAll
@Composable
private fun ChargingHistScreenPreview() = CanzePreview {
    ChargingHistScreen(
        state = ChargingHistState(
            sessions = List(10) { ChargingSessionTexts("12345", "Ok", "AC", "100", "21", "300") },
            totalKwh = "5000",
            fullCharges = "10",
        ),
        debugText = "#Debug",
    )
}
