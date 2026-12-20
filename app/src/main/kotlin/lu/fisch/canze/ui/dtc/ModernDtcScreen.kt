package lu.fisch.canze.ui.dtc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.LogCard
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern DTC screen: the same [DtcViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernDtcRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DtcViewModel =
        viewModel {
            DtcViewModel(CanZeApplication.container.dtcRepository, AppStrings::getStringSingle, cleanupScope = CanZeApplication.container.backgroundScope)
        },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Dtc.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernDtcScreen(state, viewModel::onIntent)
    }
}

/** The ECU dropdown, the Query (tonal) and Clear (outlined) buttons and the log in a card filling the rest. */
@Composable
fun ModernDtcScreen(state: DtcState, onIntent: (DtcIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        ModernSelect(
            stringResource(R.string.label_Ecu),
            state.ecus,
            state.selected,
            onSelect = { onIntent(DtcIntent.SelectEcu(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            FilledTonalButton({ onIntent(DtcIntent.Query) }, Modifier.weight(1f)) { Text(stringResource(R.string.button_QueryDTCs), maxLines = 1) }
            OutlinedButton({ onIntent(DtcIntent.Clear) }, Modifier.weight(1f)) { Text(stringResource(R.string.button_ClearDTCs), maxLines = 1) }
        }
        LogCard(state.log, Modifier.fillMaxWidth().weight(1f))
    }
}

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernDtcScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernDtcScreen(DtcState(listOf("AIRBAG", "TDB", "EVC"), 0, stringResource(R.string.help_DTC)), onIntent = {})
    }
}
