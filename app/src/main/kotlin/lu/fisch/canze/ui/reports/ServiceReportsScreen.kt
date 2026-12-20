package lu.fisch.canze.ui.reports

import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.reports.BatteryReport
import lu.fisch.canze.domain.reports.OdometerReport
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The service reports (debug builds only for now), always in the modern look. */
@Composable
fun ServiceReportsRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServiceReportsViewModel = viewModel {
        val container = CanZeApplication.container
        ServiceReportsViewModel(
            container.serviceReportsUseCase,
            container.chargingCheckUseCase,
            container.tcuInspectionUseCase,
            container.clusterTestUseCase,
            container.currentCar(),
            dispatchers = container.dispatchers,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ServiceReports.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ServiceReportsScreen(state, viewModel::onIntent)
    }
}

/** A card per report, each with its values once read. */
@Composable
fun ServiceReportsScreen(state: ServiceReportsState, onIntent: (ServiceReportsIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ModernTheme.space.screenPadding),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.l),
    ) {
        Text(stringResource(R.string.reports_intro), style = ModernTheme.type.body, color = scheme.onSurfaceVariant)
        if (!state.supported) Text(stringResource(R.string.reports_not_for_car), style = ModernTheme.type.label, color = scheme.error)
        ReportCard(
            ReportKind.BATTERY,
            R.string.reports_battery_title,
            R.string.reports_battery_text,
            state.battery?.let { batteryRows(it) },
            state,
            onIntent,
        )
        ReportCard(ReportKind.AUX, R.string.reports_aux_title, R.string.reports_aux_text, state.aux?.let { auxRows(it) }, state, onIntent)
        ReportCard(
            ReportKind.CHARGING,
            R.string.reports_charging_title,
            R.string.reports_charging_text,
            state.charging?.let { chargingRows(it) },
            state,
            onIntent,
        )
        ReportCard(ReportKind.TCU, R.string.reports_tcu_title, R.string.reports_tcu_text, state.tcu?.let { tcuRows(it) }, state, onIntent) {
            OutlinedButton({ onIntent(ServiceReportsIntent.RestartTcu) }, enabled = state.supported && state.running == null) {
                Text(stringResource(R.string.reports_tcu_restart))
            }
        }
        ClusterTestCard(state, onIntent)
        ReportCard(
            ReportKind.ODOMETER,
            R.string.reports_odometer_title,
            R.string.reports_odometer_text,
            state.odometer?.let { odometerRows(it) },
            state,
            onIntent,
        )
    }
    if (state.tcuRestart == TcuRestart.Asking) {
        AlertDialog(
            onDismissRequest = { onIntent(ServiceReportsIntent.CancelRestart) },
            confirmButton = { TextButton({ onIntent(ServiceReportsIntent.ConfirmRestart) }) { Text(stringResource(R.string.reports_tcu_restart_yes)) } },
            dismissButton = { TextButton({ onIntent(ServiceReportsIntent.CancelRestart) }) { Text(stringResource(R.string.reports_tcu_restart_no)) } },
            title = { Text(stringResource(R.string.reports_tcu_restart_title)) },
            text = { Text(stringResource(R.string.reports_tcu_restart_text)) },
        )
    }
}

@Composable
private fun ReportCard(
    kind: ReportKind,
    @StringRes title: Int,
    @StringRes text: Int,
    rows: List<ReportRow>?,
    state: ServiceReportsState,
    onIntent: (ServiceReportsIntent) -> Unit,
    actions: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val titleText = stringResource(title)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.l),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs),
    ) {
        Text(titleText, style = type.title, color = scheme.onSurface)
        Text(stringResource(text), style = type.body, color = scheme.onSurfaceVariant)
        rows?.forEach { row -> ReportLine(row) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            val running = state.running == kind
            FilledTonalButton({ onIntent(ServiceReportsIntent.Run(kind)) }, enabled = state.supported && state.running == null) {
                Text(stringResource(if (running) R.string.reports_running else R.string.reports_run))
            }
            if (rows != null) {
                OutlinedButton({
                    val report = reportText(titleText, rows)
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(titleText, report))) }
                }) { Text(stringResource(R.string.reports_copy)) }
            }
            actions()
        }
        if (kind == ReportKind.TCU) RestartStatus(state.tcuRestart)
    }
}

@Composable
private fun ReportLine(row: ReportRow) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(Modifier.fillMaxWidth()) {
        if (row.value.length > LONG_VALUE) {
            // a long value (a server URL) gets its own line instead of squeezing the label to one letter a line
            Text(row.label, style = type.body, color = scheme.onSurface)
            Text(row.value, Modifier.fillMaxWidth(), style = type.body, color = scheme.primary, textAlign = TextAlign.End)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(row.label, Modifier.weight(1f), style = type.body, color = scheme.onSurface)
                Text(row.value, style = type.body, color = scheme.primary, textAlign = TextAlign.End)
            }
        }
        if (row.note.isNotEmpty()) Text(row.note, style = type.label, color = scheme.onSurfaceVariant)
    }
}

private fun previewState(): ServiceReportsState = ServiceReportsState(
    supported = true,
    battery = BatteryReport(
        stateOfHealth = 92.0,
        realSoc = 78.4,
        packVoltage = 386.5,
        cells = List(PREVIEW_CELLS) { PREVIEW_CELL_V + (it % PREVIEW_STEPS) * PREVIEW_STEP_V },
        cellCount = PREVIEW_CELLS,
        balancingCells = 2,
        maxChargePower = 22.5,
        averageTemperature = 18.0,
        batteryKm = 84_210.0,
        lifetimeKwh = 13_904.0,
        fullCharges = 412.0,
        partialCharges = 1_204.0,
        serial = "1234567890",
    ),
    odometer = OdometerReport(
        evcKm = 84_312.0,
        clusterKm = 84_312.0,
        unit = OdometerReport.UNIT_KM,
        batteryKm = 84_210.0,
        beforeAbsToClusterKm = Double.NaN,
        beforeClusterToAbsKm = Double.NaN,
    ),
    running = ReportKind.AUX,
)

@PreviewAll
@Composable
private fun ServiceReportsScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { ServiceReportsScreen(previewState(), onIntent = {}) }
}

/** Values longer than this go on a line of their own. */
private const val LONG_VALUE = 24

private const val PREVIEW_CELLS = 96
private const val PREVIEW_CELL_V = 4.012
private const val PREVIEW_STEPS = 5
private const val PREVIEW_STEP_V = 0.004

/** What the restart of the TCU did. */
@Composable
private fun RestartStatus(restart: TcuRestart?) {
    val scheme = MaterialTheme.colorScheme
    when (restart) {
        TcuRestart.Done -> Text(stringResource(R.string.reports_tcu_restarted), style = ModernTheme.type.label, color = scheme.primary)
        is TcuRestart.Failed -> Text(stringResource(R.string.reports_tcu_restart_failed, restart.reason), style = ModernTheme.type.label, color = scheme.error)
        TcuRestart.Asking, null -> Unit
    }
}
