package lu.fisch.canze.ui.expert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.ui.theme.modern.ModernTheme

/** The changes (old → new, warnings of dangerous values) and the records, or the backup to restore. */
@Composable
internal fun ConfirmDialog(pending: PendingWrite, state: ExpertState, onIntent: (ExpertIntent) -> Unit) {
    val text: @Composable () -> Unit
    val ecuName: String
    // a write to a version the layout was not checked for needs the box ticked
    val unverified = (pending as? PendingWrite.Function)?.let { p -> state.cards.firstOrNull { it.function.key == p.key }?.verified == false } == true
    var accepted by rememberSaveable(pending) { mutableStateOf(false) }
    when (pending) {
        is PendingWrite.Function -> {
            val card = state.cards.first { it.function.key == pending.key }
            val record = card.record.orEmpty()
            val after = card.function.fields.filter { it.key in card.changes }.fold(record) { r, f -> f.bits.write(r, card.changes.getValue(f.key)) }
            ecuName = card.function.ecu.name
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (unverified) UnverifiedCheck(accepted) { accepted = it }
                    for (field in card.function.fields.filter { it.key in card.changes }) {
                        val oldValue = card.current(field)
                        val newValue = card.changes.getValue(field.key)
                        val new = field.options.firstOrNull { it.value == newValue }
                        Text(
                            stringResource(
                                R.string.expert_confirm_change,
                                stringResource(label(field.key)),
                                valueText(field, oldValue),
                                valueText(field, newValue),
                            ),
                        )
                        if (new?.dangerous == true) Text(stringResource(dangerText(field.key)), color = MaterialTheme.colorScheme.error)
                    }
                    Text(
                        stringResource(R.string.expert_confirm_record, ExpertConfigUseCase.hex(record), ExpertConfigUseCase.hex(after)),
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        is PendingWrite.Restore -> {
            ecuName = pending.backup.ecu.name
            text = { Text(stringResource(R.string.expert_confirm_restore, pending.backup.before, pending.backup.after), fontFamily = FontFamily.Monospace) }
        }
    }
    AlertDialog(
        onDismissRequest = { onIntent(ExpertIntent.Cancel) },
        confirmButton = {
            TextButton({ onIntent(ExpertIntent.Confirm) }, enabled = !unverified || accepted) { Text(stringResource(R.string.expert_confirm_yes)) }
        },
        dismissButton = { TextButton({ onIntent(ExpertIntent.Cancel) }) { Text(stringResource(R.string.expert_confirm_no)) } },
        title = { Text(stringResource(R.string.expert_confirm_title, ecuName)) },
        text = text,
    )
}

/** The warning for an ECU version the layout was not checked for, and the box that accepts it. */
@Composable
private fun UnverifiedCheck(accepted: Boolean, onAccept: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(accepted, onAccept)
        Text(stringResource(R.string.expert_confirm_unverified), color = MaterialTheme.colorScheme.error)
    }
}

/** After a write: keep it, or write the backup back at once. Only the two buttons close it. */
@Composable
internal fun ReviewDialog(backup: ExpertBackup, onIntent: (ExpertIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = { TextButton({ onIntent(ExpertIntent.Keep) }) { Text(stringResource(R.string.expert_review_keep)) } },
        dismissButton = { TextButton({ onIntent(ExpertIntent.Revert) }) { Text(stringResource(R.string.expert_review_revert)) } },
        title = { Text(stringResource(R.string.expert_review_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
                Text(stringResource(R.string.expert_review_text))
                Text(stringResource(R.string.expert_review_record, backup.after, backup.before), fontFamily = FontFamily.Monospace)
            }
        },
    )
}
