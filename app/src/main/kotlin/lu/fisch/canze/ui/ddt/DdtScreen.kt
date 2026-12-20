package lu.fisch.canze.ui.ddt

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.DdtCarScanUseCase
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.ddt.isRead
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The ECU definitions the user imports (debug builds only for now), always in the modern look. */
@Composable
fun DdtRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DdtViewModel = viewModel {
        val container = CanZeApplication.container
        DdtViewModel(
            container.ddtDefinitions,
            container.ddtBrowserUseCase,
            container.ddtWriteUseCase,
            container.dispatchers,
            DdtCarScanUseCase(container.obdRepository),
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onIntent(DdtIntent.Open(it.toString())) }
    }
    // an ECU of an archive: back goes to the archive's list (with its filters), not out of the screen
    val inArchiveEcu = state.ecu != null && state.archive != null
    val back = { if (inArchiveEcu) viewModel.onIntent(DdtIntent.ChooseEntry) else onBack() }
    BackHandler(enabled = inArchiveEcu) { viewModel.onIntent(DdtIntent.ChooseEntry) }
    ConnectionScaffold(
        Screen.Ddt.title,
        back,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        // JSON has no reliable MIME type on Android: any file, the parser rejects what is no ECU.
        DdtScreen(state, viewModel::onIntent, onPick = { picker.launch(arrayOf("*/*")) })
    }
}

/** The open ECU with its requests (filtered by name); read requests can be sent, the others are only shown. */
@Composable
fun DdtScreen(state: DdtState, onIntent: (DdtIntent) -> Unit, onPick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.s),
    ) {
        item {
            Column(Modifier.padding(top = ModernTheme.space.screenPadding), verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
                Text(stringResource(R.string.ddt_intro), style = ModernTheme.type.body, color = scheme.onSurfaceVariant)
                FilledTonalButton(onPick, enabled = !state.loading) { Text(stringResource(R.string.ddt_open)) }
                state.loadFailure?.let { Text(stringResource(R.string.ddt_open_failed, it), style = ModernTheme.type.label, color = scheme.error) }
                if (state.ecu != null && state.archive != null) {
                    OutlinedButton({ onIntent(DdtIntent.ChooseEntry) }, enabled = state.running == null) { Text(stringResource(R.string.ddt_choose_entry)) }
                }
                state.ecu?.let { EcuHeading(it) }
                state.entryMatch?.let { CarMatchLabel(it) }
            }
        }
        if (state.ecu == null && state.entries.isNotEmpty()) archiveEntries(state, onIntent)
        if (state.ecu != null) {
            item {
                OutlinedTextField(
                    state.filter,
                    { onIntent(DdtIntent.Filter(it)) },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.ddt_filter)) },
                    singleLine = true,
                )
            }
            items(state.requests, key = { it.name }) { request ->
                val status = state.writeStatus?.takeIf { it.request == request.name }
                RequestCard(request, request.name in state.writable, state.readings[request.name], status, state.running, onIntent)
            }
        }
        item { DdtBackupList(state, onIntent, Modifier.padding(vertical = ModernTheme.space.screenPadding)) }
    }
    DdtDialogs(state, onIntent)
}

@Composable
private fun DdtDialogs(state: DdtState, onIntent: (DdtIntent) -> Unit) {
    val ecu = state.ecu ?: return
    val edit = state.edit
    val review = state.review
    val restoring = state.restoring
    when {
        review != null -> ReviewDialog(review, onIntent)
        restoring != null -> RestoreDialog(restoring, onIntent)
        edit?.confirming == true -> ConfirmDialog(ecu, edit, onIntent)
        edit != null -> EditDialog(ecu, edit, onIntent)
    }
}

@Composable
private fun EcuHeading(ecu: DdtEcu) {
    val ids = "%X → %X".format(ecu.address.toId, ecu.address.fromId)
    Column {
        Text(ecu.name, style = ModernTheme.type.title, color = MaterialTheme.colorScheme.onSurface)
        Text(
            stringResource(R.string.ddt_ecu, ids, ecu.requests.size, ecu.requests.count { it.isRead }),
            style = ModernTheme.type.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RequestCard(
    request: DdtRequest,
    writable: Boolean,
    reading: DdtReading?,
    status: DdtWriteStatus?,
    running: String?,
    onIntent: (DdtIntent) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.m),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xxs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(request.name, style = ModernTheme.type.body, color = scheme.onSurface)
                Text(request.sent.uppercase(), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
            }
            if (request.isRead) {
                FilledTonalButton({ onIntent(DdtIntent.Read(request.name)) }, enabled = running == null) {
                    Text(stringResource(if (running == request.name) R.string.ddt_reading else R.string.ddt_read))
                }
            } else if (writable) {
                OutlinedButton({ onIntent(DdtIntent.Edit(request.name)) }, enabled = running == null) {
                    Text(stringResource(if (running == request.name) R.string.ddt_reading else R.string.ddt_edit))
                }
            } else {
                Text(stringResource(R.string.ddt_not_sent), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
            }
        }
        status?.let { WriteStatus(it) }
        when (reading) {
            null -> Unit

            is DdtReading.Failed -> Text(stringResource(R.string.ddt_failed, reading.reason), style = ModernTheme.type.label, color = scheme.error)

            is DdtReading.Values -> for ((name, value) in reading.values) {
                Text("$name: ${ddtText(value)}", style = ModernTheme.type.label, color = scheme.onSurface)
            }
        }
    }
}

@Composable
internal fun WriteStatus(status: DdtWriteStatus) {
    val scheme = MaterialTheme.colorScheme
    val (text, color) = when (status) {
        is DdtWriteStatus.Failed -> stringResource(R.string.ddt_status_failed, status.reason) to scheme.error
        is DdtWriteStatus.Kept -> stringResource(R.string.ddt_status_kept) to scheme.primary
        is DdtWriteStatus.Restored -> stringResource(R.string.ddt_status_restored) to scheme.primary
        is DdtWriteStatus.RestoreFailed -> stringResource(R.string.ddt_status_restore_failed, status.reason) to scheme.error
    }
    Text(text, style = ModernTheme.type.label, color = color)
}

@PreviewAll
@Composable
private fun DdtScreenPreview() = CanzePreview {
    ModernTheme {
        val read = DdtRequest("Lecture Config Entretien", "220201", "620201")
        val write = DdtRequest("Ecriture", "2e0201", "6e0201", manual = true)
        val ecu = DdtEcu("TdB_X10", EcuAddress("TDB", PREVIEW_TO, PREVIEW_FROM), requests = listOf(read, write))
        val reading = DdtReading.Values(mapOf("Intervalle km" to DdtValue.Number(PREVIEW_KM, "km")))
        DdtScreen(DdtState(ecu = ecu, readings = mapOf(read.name to reading)), onIntent = {}, onPick = {})
    }
}

private const val PREVIEW_TO = 0x743
private const val PREVIEW_FROM = 0x763
private const val PREVIEW_KM = 15_000.0
