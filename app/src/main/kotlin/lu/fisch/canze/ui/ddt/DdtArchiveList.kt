package lu.fisch.canze.ui.ddt

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.CarMatch
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The ECUs of the open archive, searchable; picking one opens it. */
internal fun LazyListScope.archiveEntries(state: DdtState, onIntent: (DdtIntent) -> Unit) {
    val shown = state.shownEntries
    item {
        Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.s), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ddt_archive, state.entries.size, shown.size),
                    Modifier.weight(1f),
                    style = ModernTheme.type.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.entriesHaveCars && !(state.onlyCar && state.car != null)) {
                    FilterChip(state.onlyZoe, { onIntent(DdtIntent.OnlyZoe(!state.onlyZoe)) }, { Text(stringResource(R.string.ddt_only_zoe)) })
                }
            }
            CarScanRow(state, onIntent)
            OutlinedTextField(
                state.entryFilter,
                { onIntent(DdtIntent.FilterEntries(it)) },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.ddt_entry_filter)) },
                singleLine = true,
            )
        }
    }
    items(shown, key = { it.file }) { entry ->
        EntryRow(entry, state.carMatches[entry.file], enabled = !state.loading) { onIntent(DdtIntent.OpenEntry(entry.file)) }
    }
}

/** Reads the ECUs of the car (their identification), then filters the archive to them. */
@Composable
private fun CarScanRow(state: DdtState, onIntent: (DdtIntent) -> Unit) {
    val car = state.car
    Row(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.s), verticalAlignment = Alignment.CenterVertically) {
        val text = when {
            state.scanning -> stringResource(R.string.ddt_scanning)
            car == null -> stringResource(R.string.ddt_scan_hint)
            car.isEmpty() -> stringResource(R.string.ddt_scan_none)
            else -> stringResource(R.string.ddt_scan_found, car.size, state.carMatches.size)
        }
        Text(text, Modifier.weight(1f), style = ModernTheme.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            state.scanning -> CircularProgressIndicator(Modifier.size(ModernTheme.space.l))
            !car.isNullOrEmpty() -> FilterChip(state.onlyCar, { onIntent(DdtIntent.OnlyCar(!state.onlyCar)) }, { Text(stringResource(R.string.ddt_only_car)) })
            else -> Unit
        }
        if (!state.scanning) {
            TextButton({ onIntent(DdtIntent.ScanCar) }, enabled = state.running == null) {
                Text(stringResource(if (car == null) R.string.ddt_scan else R.string.ddt_scan_again))
            }
        }
    }
}

@Composable
private fun EntryRow(entry: DdtArchiveEntry, match: CarMatch?, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainer, ModernShapeTokens.card)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(ModernTheme.space.m),
    ) {
        Text(entry.name, style = ModernTheme.type.body, color = scheme.onSurface)
        match?.let { CarMatchLabel(it) }
        val details = listOf(entry.group, entry.projects.joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · ")
        if (details.isNotEmpty()) Text(details, style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
    }
}

@PreviewAll
@Composable
private fun DdtArchivePreview() = CanzePreview {
    ModernTheme {
        val entries = listOf(
            DdtArchiveEntry("TdB_X10_V1.12_20141118T091112.json", "TdB_X10_V1.12", "Tableau de bord", listOf("x10")),
            DdtArchiveEntry("TCU_GEN2_V3.2_20151109T114222.json", "TCU_GEN2_V3.2", "TCU", listOf("x07", "x10")),
            DdtArchiveEntry("ABS_x52.json", "ABS_x52", "ABS", listOf("x52")),
        )
        DdtScreen(DdtState(archive = "ecu.zip", entries = entries), onIntent = {}, onPick = {})
    }
}

@PreviewAll
@Composable
private fun DdtArchiveCarPreview() = CanzePreview {
    ModernTheme {
        val ident = EcuIdent("21", "BT2", "1607", "0600")
        val entries = listOf(
            DdtArchiveEntry("TCU_GEN2.5_v3.3.json", "TCU_GEN2.5_v3.3", "TCU", listOf("x10"), "77", listOf(ident)),
            DdtArchiveEntry("TCU_GEN2_V3.2.json", "TCU_GEN2_V3.2", "TCU", listOf("x10"), "77", listOf(ident.copy(soft = "1500"))),
        )
        DdtScreen(DdtState(archive = "ecu.zip", entries = entries, car = mapOf("77" to ident), onlyCar = true), onIntent = {}, onPick = {})
    }
}

/** Fits the scanned car; a different version is a warning (orange): its requests may not match the ECU. */
@Composable
internal fun CarMatchLabel(match: CarMatch, modifier: Modifier = Modifier) {
    val exact = match == CarMatch.EXACT
    Text(
        stringResource(if (exact) R.string.ddt_in_car else R.string.ddt_in_car_close),
        modifier,
        style = ModernTheme.type.label,
        color = if (exact) MaterialTheme.colorScheme.primary else DataColors.warning,
        fontWeight = if (exact) null else FontWeight.Bold,
    )
}
