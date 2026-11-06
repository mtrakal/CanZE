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
import androidx.compose.ui.res.stringArrayResource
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
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme

/** The charging history screen (was `ChargingHistActivity`). */
@Composable
fun ChargingHistRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    val container = CanZeApplication.container
    val endStatuses = stringArrayResource(R.array.list_ChargingHistEnd).toList()
    val types = stringArrayResource(R.array.list_ChargingHistTyp).toList()
    val viewModel = viewModel { ChargingHistViewModel(container.observeChargingHistory, endStatuses, types) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingHist.title, onBack, onBluetoothClick) {
        ChargingHistScreen(state, rememberDebugText())
    }
}

/**
 * `activity_charginghist.xml` 1:1: the table of the last ten sessions (columns as wide as their
 * content plus an equal share of the rest), the summary table and the debug line.
 */
@Composable
fun ChargingHistScreen(state: ChargingHistState, debugText: String) {
    val spacing = CanzeTheme.spacing
    val header = CanzeTheme.text.bodyBold
    Column(Modifier.fillMaxSize().padding(spacing.screen)) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            ViewText(stringResource(R.string.header_ChargingHistory), Modifier.fillMaxWidth(), style = header)
            val titles = listOf(
                R.string.label_distance, R.string.label_EndOfChargeStatus, R.string.label_TypeOfCharge,
                R.string.label_EndSoc, R.string.label_EndBatteryTemp, R.string.label_HistDuration,
            ).map { stringResource(it) }
            ViewTable(
                listOf(sessionRow(titles)) + state.sessions.map {
                    sessionRow(listOf(it.odometer, it.endStatus, it.type, it.endSoc, it.endTemperature, it.duration))
                },
            )
            ViewText(stringResource(R.string.header_ChargeSummary), Modifier.padding(top = spacing.medium), style = header)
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

/** Six cells of `layout_weight="1"`. */
private fun sessionRow(texts: List<String>) = TableRowSpec(texts.map { TableCell(it, weight = 1f) })

/** Label weight 2, value weight 1 right aligned. */
private fun summaryRow(label: String, value: String) = TableRowSpec(
    listOf(TableCell(label, weight = 2f), TableCell(value, weight = 1f, gravity = Alignment.TopEnd)),
)
