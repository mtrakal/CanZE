package lu.fisch.canze.ui.alldata

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.domain.alldata.QueryAllDataUseCase
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.CanzeSpinner
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.KeepPollerHalted
import lu.fisch.canze.ui.components.LogText
import lu.fisch.canze.ui.components.WeightedRow
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** "All data" (was `AllDataActivity`). */
@Composable
fun AllDataRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AllDataViewModel = viewModel {
        val container = CanZeApplication.container
        AllDataViewModel(
            QueryAllDataUseCase(container.allDataSource, container.obdRepository),
            container.dumpWriter(),
            container.messages,
            AppStrings::getStringSingle,
            dispatchers = container.dispatchers,
            cleanupScope = container.backgroundScope,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // as AllDataActivity: setDoRestartQueueOnResume(false)
    KeepPollerHalted()
    ConnectionScaffold(Screen.AllData.title, onBack, onBluetoothClick, modifier) {
        AllDataScreen(state, viewModel::onIntent)
    }
}

/**
 * `activity_alldata.xml` 1:1: the ECU spinner and the "All data" button (weights 1 : 1 on top of
 * their natural widths), the scrolling text, the large progress spinner in the middle while busy.
 */
@Composable
fun AllDataScreen(state: AllDataState, onIntent: (AllDataIntent) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(CanzeTheme.spacing.screen)) {
        Column(Modifier.fillMaxSize()) {
            WeightedRow(listOf(1f, 1f), Modifier.fillMaxWidth()) {
                CanzeSpinner(state.ecus, state.selected, onSelect = { onIntent(AllDataIntent.SelectEcu(it)) })
                CanzeButton(stringResource(R.string.button_AllData), onClick = { onIntent(AllDataIntent.Query) })
            }
            LogText(state.log, Modifier.fillMaxWidth().weight(1f))
        }
        if (state.busy) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center).size(CanzeTheme.dimens.spinnerLarge),
                color = CanzeTheme.colors.accent,
            )
        }
    }
}

@PreviewAll
@Composable
private fun AllDataScreenPreview() = CanzePreview(showWholeScreen = true) {
    AllDataScreen(
        AllDataState(listOf("AIRBAG", "TDB", "EVC"), 0, "Query Airbag (renault ID:756)\n772.5003.0,Session,Nan,\n", busy = true),
        onIntent = {},
    )
}
