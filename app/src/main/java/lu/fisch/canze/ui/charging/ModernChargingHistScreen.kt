package lu.fisch.canze.ui.charging

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern charging history: the same [ChargingHistViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernChargingHistRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingHistViewModel = LocalResources.current.let { resources ->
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
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ChargingHist.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernChargingHistScreen(state, rememberDebugText())
    }
}

/**
 * The charging summary as tiles, then the last ten sessions as cards (odometer and type, end
 * status, end state of charge, temperature and duration), and the debug line. Scrolls.
 */
@Composable
fun ModernChargingHistScreen(state: ChargingHistState, debugText: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            Header(stringResource(R.string.header_ChargeSummary))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                ValueTile(stringResource(R.string.label_TotKwh), state.totalKwh, Modifier.weight(1f))
                ValueTile(stringResource(R.string.label_TotKwhRegen), state.regenKwh, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                ValueTile(stringResource(R.string.label_CountFull), state.fullCharges, Modifier.weight(1f))
                ValueTile(stringResource(R.string.label_CountPartial), state.partialCharges, Modifier.weight(1f))
            }
            Header(stringResource(R.string.header_ChargingHistory))
            state.sessions.forEach { SessionCard(it) }
        }
        DebugLine(debugText)
    }
}

@Composable
private fun Header(title: String) {
    Text(title, Modifier.padding(top = HEADER_TOP), style = ModernTheme.type.cardTitle, color = MaterialTheme.colorScheme.primary)
}

/** One session: the odometer large with the type on the right, then the end status and three small values. */
@Composable
private fun SessionCard(session: ChargingSessionTexts) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.label_distance), style = type.label, color = scheme.onSurfaceVariant, maxLines = 1)
                Text(session.odometer, style = type.valueChipCompact, color = scheme.onSurface, maxLines = 1)
            }
            Text(
                session.type,
                Modifier.clip(ModernShapeTokens.full).background(scheme.secondaryContainer).padding(horizontal = CHIP_H, vertical = CHIP_V),
                style = type.cardTitle,
                color = scheme.onSecondaryContainer,
                maxLines = 1,
            )
        }
        Text(
            "${stringResource(R.string.label_EndOfChargeStatus)}: ${session.endStatus}",
            Modifier.padding(top = SMALL_GAP),
            style = type.body,
            color = scheme.onSurface,
            maxLines = 2,
        )
        Row(Modifier.fillMaxWidth().padding(top = SMALL_GAP)) {
            SmallValue(stringResource(R.string.label_EndSoc), session.endSoc, Modifier.weight(1f))
            SmallValue(stringResource(R.string.label_EndBatteryTemp), session.endTemperature, Modifier.weight(1f))
            SmallValue(stringResource(R.string.label_HistDuration), session.duration, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SmallValue(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Text(label, style = ModernTheme.type.label, color = scheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
    }
}

private val GAP = 8.dp
private val SMALL_GAP = 6.dp
private val HEADER_TOP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val CHIP_H = 12.dp
private val CHIP_V = 4.dp

@PreviewAll
@Composable
private fun ModernChargingHistScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernChargingHistScreen(
            ChargingHistState(
                sessions = List(10) { ChargingSessionTexts("12345", "Ok", "AC", "100", "21", "300") },
                totalKwh = "5000",
                fullCharges = "10",
            ),
            debugText = "#Debug",
        )
    }
}
