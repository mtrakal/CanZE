package lu.fisch.canze.ui.busrecord

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.busrecord.BusRange
import lu.fisch.canze.domain.busrecord.BusRecordResult
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The bus recorder (debug builds only), always in the modern look. */
@Composable
fun BusRecorderRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BusRecorderViewModel = viewModel {
        val container = CanZeApplication.container
        BusRecorderViewModel(container.recordBusUseCase, container.dispatchers)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.BusRecorder.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        BusRecorderScreen(state, viewModel::onIntent)
    }
}

/** The blocks and time per block, start / stop / mark, how it ended and what each id did. */
@Composable
fun BusRecorderScreen(state: BusRecorderState, onIntent: (BusRecorderIntent) -> Unit, modifier: Modifier = Modifier) {
    val space = ModernTheme.space
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(space.screenPadding),
        verticalArrangement = Arrangement.spacedBy(space.s),
    ) {
        item { Settings(state, onIntent) }
        item { Controls(state, onIntent) }
        if (state.ids.isNotEmpty()) item { Text(stringResource(R.string.bus_ids_heading), style = ModernTheme.type.title) }
        items(state.ids, key = { it.id }) { IdRow(it) }
    }
}

@Composable
private fun Settings(state: BusRecorderState, onIntent: (BusRecorderIntent) -> Unit) {
    val type = ModernTheme.type
    Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
        Text(stringResource(R.string.bus_intro), style = type.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.bus_ranges), style = type.label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            for (range in BusRange.ALL) {
                FilterChip(
                    selected = range.first in state.ranges,
                    onClick = { onIntent(BusRecorderIntent.ToggleRange(range.first)) },
                    label = { Text("%03X–%03X".format(range.first, range.last), fontFamily = FontFamily.Monospace) },
                    enabled = !state.recording,
                )
            }
        }
        Text(stringResource(R.string.bus_dwell), style = type.label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            for (seconds in BusRecorderState.DWELLS) {
                FilterChip(
                    selected = seconds == state.dwellSeconds,
                    onClick = { onIntent(BusRecorderIntent.Dwell(seconds)) },
                    label = { Text(stringResource(R.string.bus_seconds, seconds)) },
                    enabled = !state.recording,
                )
            }
        }
    }
}

@Composable
private fun Controls(state: BusRecorderState, onIntent: (BusRecorderIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            if (state.recording) {
                OutlinedButton({ onIntent(BusRecorderIntent.Stop) }) { Text(stringResource(R.string.bus_stop)) }
                Button({ onIntent(BusRecorderIntent.Mark) }) { Text(stringResource(R.string.bus_mark, state.marks + 1)) }
            } else {
                FilledTonalButton({ onIntent(BusRecorderIntent.Start) }, enabled = state.canStart) { Text(stringResource(R.string.bus_start)) }
            }
        }
        if (state.recording) Text(stringResource(R.string.bus_recording, state.frames, state.marks), style = ModernTheme.type.label)
        state.result?.let { Text(resultText(it), style = ModernTheme.type.label, color = resultColor(it)) }
    }
}

@Composable
@ReadOnlyComposable
private fun resultText(result: BusRecordResult): String = when (result) {
    BusRecordResult.NoDongle -> stringResource(R.string.bus_no_dongle)

    BusRecordResult.NoFile -> stringResource(R.string.bus_no_file)

    is BusRecordResult.Done -> stringResource(R.string.bus_done, result.frames, result.file) +
        result.problem?.let { "\n" + stringResource(R.string.bus_dongle_said, it) }.orEmpty()
}

@Composable
@ReadOnlyComposable
private fun resultColor(result: BusRecordResult) =
    if (result is BusRecordResult.Done && result.problem == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

/** One id: its data, frames and changes; bold and coloured when it changed after the last mark. */
@Composable
private fun IdRow(stat: BusIdStat) {
    val color = if (stat.changedSinceMark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val weight = if (stat.changedSinceMark) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.s)) {
        Text("%03X".format(stat.id), fontFamily = FontFamily.Monospace, fontWeight = weight, color = color)
        Text(stat.last, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontWeight = weight, color = color)
        Text(stringResource(R.string.bus_counts, stat.frames, stat.changes), style = ModernTheme.type.label)
    }
}

@PreviewAll
@Composable
private fun BusRecorderScreenPreview() {
    CanzePreview {
        BusRecorderScreen(previewState(), onIntent = {})
    }
}

@Suppress("MagicNumber")
internal fun previewState() = BusRecorderState(
    ranges = setOf(0x400, 0x500, 0x600),
    recording = true,
    frames = 1234,
    marks = 2,
    ids = listOf(
        BusIdStat(0x42e, 210, "1F4A0000C000", 3, changedSinceMark = false),
        BusIdStat(0x5d7, 180, "00000000FF", 0, changedSinceMark = false),
        BusIdStat(0x625, 40, "8020000000", 2, changedSinceMark = true),
    ),
)
