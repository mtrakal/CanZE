package lu.fisch.canze.ui.ddt

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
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
                if (state.entriesHaveCars) {
                    FilterChip(state.onlyZoe, { onIntent(DdtIntent.OnlyZoe(!state.onlyZoe)) }, { Text(stringResource(R.string.ddt_only_zoe)) })
                }
            }
            OutlinedTextField(
                state.entryFilter,
                { onIntent(DdtIntent.FilterEntries(it)) },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.ddt_entry_filter)) },
                singleLine = true,
            )
        }
    }
    items(shown, key = { it.file }) { entry -> EntryRow(entry, enabled = !state.loading) { onIntent(DdtIntent.OpenEntry(entry.file)) } }
}

@Composable
private fun EntryRow(entry: DdtArchiveEntry, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainer, ModernShapeTokens.card)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(ModernTheme.space.m),
    ) {
        Text(entry.name, style = ModernTheme.type.body, color = scheme.onSurface)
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
