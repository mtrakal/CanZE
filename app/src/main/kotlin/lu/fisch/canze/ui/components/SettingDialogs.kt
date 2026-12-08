package lu.fisch.canze.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/*
 * The dialogs of a settings screen (Material 3 `AlertDialog` in the CanZE colours; the old ones
 * were platform `AlertDialog`s).
 */

/** A `ListPreference` dialog: the entries with radio buttons, [selected] checked; "Cancel". */
@Composable
fun SettingChoiceDialog(
    title: String,
    entries: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = {
            LazyColumn {
                itemsIndexed(entries) { index, entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = index == selected, role = Role.RadioButton) { onPick(index) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = index == selected, onClick = null)
                        Text(entry, Modifier.padding(start = CanzeTheme.spacing.setting), style = CanzeTheme.text.settingTitle)
                    }
                }
            }
        },
        confirmButton = { DialogButton(stringResource(android.R.string.cancel), onDismiss) },
    )
}

/** A dialog with a plain list ([entries] picked by a tap) and "Cancel", e.g. the found BLE dongles. */
@Composable
fun SettingListDialog(title: String, entries: List<String>, onPick: (Int) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = {
            LazyColumn {
                itemsIndexed(entries) { index, entry ->
                    Text(
                        entry,
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(index) }
                            .padding(vertical = CanzeTheme.spacing.small),
                        style = CanzeTheme.text.listItem,
                    )
                }
            }
        },
        confirmButton = { DialogButton(stringResource(android.R.string.cancel), onDismiss) },
    )
}

/** An `EditTextPreference` dialog: the text, "OK" stores it, "Cancel". */
@Composable
fun SettingTextDialog(title: String, value: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf(value) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = { TextField(text, onValueChange = { text = it }, Modifier.fillMaxWidth(), singleLine = true) },
        confirmButton = { DialogButton(stringResource(android.R.string.ok)) { onConfirm(text) } },
        dismissButton = { DialogButton(stringResource(android.R.string.cancel), onDismiss) },
    )
}

/** A message with one or two buttons; back or a tap outside only closes it ([onDismiss]). */
@Composable
fun SettingMessageDialog(
    title: String,
    message: AnnotatedString,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismiss: String? = null,
    onDismissButton: () -> Unit = onDismiss,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { DialogButton(confirm, onConfirm) },
        dismissButton = dismiss?.let { { DialogButton(it, onDismissButton) } },
    )
}

@Composable
private fun DialogButton(text: String, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text) }

@PreviewAll
@Composable
private fun SettingChoiceDialogPreview() = CanzePreview(showWholeScreen = true) {
    SettingChoiceDialog("Theme", listOf("Follow system", "Dark", "Light"), selected = 0, onPick = {}, onDismiss = {})
}

@PreviewAll
@Composable
private fun SettingTextDialogPreview() = CanzePreview(showWholeScreen = true) {
    SettingTextDialog("Device address", "192.168.0.10:35000", onConfirm = {}, onDismiss = {})
}

@PreviewAll
@Composable
private fun SettingMessageDialogPreview() = CanzePreview(showWholeScreen = true) {
    SettingMessageDialog("Attention", AnnotatedString("Are you sure?"), confirm = "Yes", onConfirm = {}, onDismiss = {}, dismiss = "No")
}

@PreviewAll
@Composable
private fun SettingListDialogPreview() = CanzePreview(showWholeScreen = true) {
    SettingListDialog("BLE dongles found: 2", listOf("Vgate (BLE)\nAA:BB:CC:DD:EE:FF", "Phone (BLE)\n11:22:33:44:55:66"), onPick = {}, onDismiss = {})
}
