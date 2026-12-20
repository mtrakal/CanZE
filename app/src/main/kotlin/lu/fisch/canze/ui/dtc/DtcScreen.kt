package lu.fisch.canze.ui.dtc

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.CanzeSpinner
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LogText
import lu.fisch.canze.ui.components.WeightedRow
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The DTC screen (was `DtcActivity`). */
@Composable
fun DtcRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DtcViewModel =
        viewModel {
            DtcViewModel(CanZeApplication.container.dtcRepository, AppStrings::getStringSingle, cleanupScope = CanZeApplication.container.backgroundScope)
        },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Dtc.title, onBack, onBluetoothClick, modifier) {
        DtcScreen(state, viewModel::onIntent)
    }
}

/**
 * `activity_dtc.xml` 1:1: a table row with the ECU spinner and the Query / Clear buttons (weights
 * 1 : 1 : 1 on top of their natural widths), the scrolling log below.
 */
@Composable
fun DtcScreen(state: DtcState, onIntent: (DtcIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(CanzeTheme.spacing.screen)) {
        WeightedRow(listOf(1f, 1f, 1f), Modifier.fillMaxWidth()) {
            CanzeSpinner(state.ecus, state.selected, onSelect = { onIntent(DtcIntent.SelectEcu(it)) })
            CanzeButton(stringResource(R.string.button_QueryDTCs), onClick = { onIntent(DtcIntent.Query) })
            CanzeButton(stringResource(R.string.button_ClearDTCs), onClick = { onIntent(DtcIntent.Clear) })
        }
        LogText(state.log, Modifier.fillMaxWidth().weight(1f))
    }
}

@PreviewAll
@Composable
private fun DtcScreenPreview() = CanzePreview(showWholeScreen = true) {
    DtcScreen(DtcState(listOf("AIRBAG", "TDB", "EVC"), 0, stringResource(R.string.help_DTC)), onIntent = {})
}
