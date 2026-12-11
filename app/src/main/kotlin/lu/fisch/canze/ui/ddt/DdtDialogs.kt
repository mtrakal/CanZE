package lu.fisch.canze.ui.ddt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.ui.theme.modern.ModernTheme

/** The editor of a write: a field per data item (a menu for value lists), then the confirmation. */
@Composable
internal fun EditDialog(ecu: DdtEcu, edit: DdtEdit, onIntent: (DdtIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(DdtIntent.CancelWrite) },
        confirmButton = { TextButton({ onIntent(DdtIntent.AskWrite) }) { Text(stringResource(R.string.ddt_write)) } },
        dismissButton = { TextButton({ onIntent(DdtIntent.CancelWrite) }) { Text(stringResource(R.string.ddt_cancel)) } },
        title = { Text(edit.request) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
                Text(stringResource(R.string.ddt_edit_text), style = ModernTheme.type.label)
                for ((name, text) in edit.inputs) {
                    val data = ecu.data[name] ?: continue
                    InputField(data, text, invalid = name in edit.invalid) { onIntent(DdtIntent.Input(name, it)) }
                }
            }
        },
    )
}

@Composable
private fun InputField(data: DdtData, text: String, invalid: Boolean, onChange: (String) -> Unit) {
    if (!data.scaled && !data.ascii && data.list.isNotEmpty()) {
        var open by remember { mutableStateOf(false) }
        Column {
            Text(data.name, style = ModernTheme.type.label)
            Box {
                OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(data.list[text.toLongOrNull()] ?: text) }
                DropdownMenu(open, { open = false }) {
                    for ((raw, entry) in data.list) {
                        DropdownMenuItem(
                            text = { Text("$entry ($raw)") },
                            onClick = {
                                onChange(raw.toString())
                                open = false
                            },
                        )
                    }
                }
            }
        }
    } else {
        OutlinedTextField(
            text,
            onChange,
            Modifier.fillMaxWidth(),
            label = { Text(data.name) },
            suffix = data.unit.takeIf { it.isNotEmpty() && data.scaled }?.let { unit -> { Text(unit) } },
            isError = invalid,
            supportingText = if (invalid) ({ Text(stringResource(R.string.ddt_invalid)) }) else null,
            singleLine = true,
        )
    }
}

/** "Write it?" with the changes: Yes writes (after the backup), No writes nothing. */
@Composable
internal fun ConfirmDialog(ecu: DdtEcu, edit: DdtEdit, onIntent: (DdtIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(DdtIntent.CancelWrite) },
        confirmButton = { TextButton({ onIntent(DdtIntent.ConfirmWrite) }) { Text(stringResource(R.string.expert_confirm_yes)) } },
        dismissButton = { TextButton({ onIntent(DdtIntent.CancelWrite) }) { Text(stringResource(R.string.expert_confirm_no)) } },
        title = { Text(stringResource(R.string.expert_confirm_title, ecu.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xxs)) {
                Text(edit.request, style = ModernTheme.type.body)
                for ((name, text) in edit.inputs) {
                    val old = edit.before[name].orEmpty()
                    if (old != text) Text(stringResource(R.string.expert_confirm_change, name, old, text), style = ModernTheme.type.label)
                }
                Text(stringResource(R.string.ddt_confirm_text), style = ModernTheme.type.label)
            }
        },
    )
}

/** After a write: the values before and as read back; "Everything OK" or "Restore the backup", nothing else closes it. */
@Composable
internal fun ReviewDialog(review: DdtReview, onIntent: (DdtIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = { TextButton({ onIntent(DdtIntent.Keep) }) { Text(stringResource(R.string.expert_review_keep)) } },
        dismissButton = { TextButton({ onIntent(DdtIntent.Revert) }) { Text(stringResource(R.string.expert_review_revert)) } },
        title = { Text(stringResource(R.string.expert_review_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xxs)) {
                Text(stringResource(R.string.expert_review_text), style = ModernTheme.type.body)
                for ((name, value) in review.backup.values) {
                    val now = review.after[name]?.let(::ddtText) ?: "?"
                    Text(
                        stringResource(R.string.expert_confirm_change, name, ddtText(value), now),
                        style = ModernTheme.type.label,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    )
}
