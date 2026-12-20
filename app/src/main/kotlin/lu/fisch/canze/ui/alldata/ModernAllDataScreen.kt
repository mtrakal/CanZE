package lu.fisch.canze.ui.alldata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.domain.alldata.QueryAllDataUseCase
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.KeepPollerHalted
import lu.fisch.canze.ui.modern.LogCard
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern "All data": the same [AllDataViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernAllDataRoute(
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
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.AllData.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernAllDataScreen(state, viewModel::onIntent)
    }
}

/** The ECU dropdown, the "All data" button, the log in a card; a progress indicator over it while busy. */
@Composable
fun ModernAllDataScreen(state: AllDataState, onIntent: (AllDataIntent) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            ModernSelect(
                stringResource(R.string.label_Ecu),
                state.ecus,
                state.selected,
                onSelect = { onIntent(AllDataIntent.SelectEcu(it)) },
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton({ onIntent(AllDataIntent.Query) }, Modifier.fillMaxWidth(), enabled = !state.busy) {
                Text(stringResource(R.string.button_AllData), maxLines = 1)
            }
            LogCard(state.log, Modifier.fillMaxWidth().weight(1f))
        }
        if (state.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernAllDataScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernAllDataScreen(
            AllDataState(listOf("AIRBAG", "TDB", "EVC"), 0, "Query Airbag (renault ID:756)\n772.5003.0,Session,Nan,\n", busy = true),
            onIntent = {},
        )
    }
}
