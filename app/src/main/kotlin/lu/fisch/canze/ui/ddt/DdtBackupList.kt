package lu.fisch.canze.ui.ddt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import java.text.DateFormat
import java.util.Date
import lu.fisch.canze.R
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme

/** The backups of the DDT writes; those of the open definition can be written back (after a confirmation). */
@Composable
internal fun DdtBackupList(state: DdtState, onIntent: (DdtIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
        Text(stringResource(R.string.expert_backups), style = type.title, color = scheme.onSurface)
        state.restoreStatus?.let { WriteStatus(it) }
        if (state.backups.isEmpty()) {
            Text(stringResource(R.string.expert_no_backups), style = type.body, color = scheme.onSurfaceVariant)
        } else if (state.restorable.size < state.backups.size) {
            Text(stringResource(R.string.ddt_backups_hint), style = type.label, color = scheme.onSurfaceVariant)
        }
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        for (backup in state.backups) {
            Row(
                Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(backup.function, style = type.body, color = scheme.onSurface)
                    Text(format.format(Date(backup.timeMs)), style = type.label, color = scheme.onSurfaceVariant)
                    val restored = if (backup.restored) " · " + stringResource(R.string.expert_restored) else ""
                    Text("${backup.before} → ${backup.after}$restored", style = type.label, color = scheme.onSurfaceVariant, fontFamily = FontFamily.Monospace)
                }
                TextButton({ onIntent(DdtIntent.Restore(backup.id)) }, enabled = state.running == null && backup.id in state.restorable) {
                    Text(stringResource(R.string.expert_restore))
                }
            }
        }
    }
}

/** "Write the backup back?" Yes / No. */
@Composable
internal fun RestoreDialog(backup: ExpertBackup, onIntent: (DdtIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(DdtIntent.CancelRestore) },
        confirmButton = { TextButton({ onIntent(DdtIntent.ConfirmRestore) }) { Text(stringResource(R.string.expert_confirm_yes)) } },
        dismissButton = { TextButton({ onIntent(DdtIntent.CancelRestore) }) { Text(stringResource(R.string.expert_confirm_no)) } },
        title = { Text(backup.function) },
        text = { Text(stringResource(R.string.expert_confirm_restore, backup.before, backup.after)) },
    )
}
