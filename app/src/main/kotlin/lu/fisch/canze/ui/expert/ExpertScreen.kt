package lu.fisch.canze.ui.expert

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertCable
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.expert.ExpertField
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The expert mode (debug builds only for now), always in the modern look. */
@Composable
fun ExpertRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExpertViewModel = viewModel {
        val container = CanZeApplication.container
        ExpertViewModel(container.expertConfigUseCase, container.expertBackups, container.currentCar(), io = container.io)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Expert.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ExpertScreen(state, viewModel::onIntent)
    }
}

/** The warning, a card per function, the backups and the confirmation of a pending write. */
@Composable
fun ExpertScreen(state: ExpertState, onIntent: (ExpertIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ModernTheme.space.screenPadding),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.l),
    ) {
        Text(
            stringResource(R.string.expert_warning),
            Modifier.fillMaxWidth().background(scheme.errorContainer, ModernShapeTokens.card).padding(ModernTheme.space.l),
            style = ModernTheme.type.body,
            color = scheme.onErrorContainer,
        )
        for (card in state.cards) FunctionCard(card, enabled = !state.busy, onIntent)
        BackupList(state, onIntent)
    }
    state.pending?.let { ConfirmDialog(it, state, onIntent) }
}

@Composable
private fun FunctionCard(card: ExpertCard, enabled: Boolean, onIntent: (ExpertIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val function = card.function
    val key = function.key
    Column(
        Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.l),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs),
    ) {
        Text(stringResource(label(key)), style = type.title, color = scheme.onSurface)
        Text(stringResource(FUNCTION_TEXTS.getValue(key)), style = type.body, color = scheme.onSurfaceVariant)
        Text(
            stringResource(R.string.expert_ecu, function.ecu.name, hexId(function.ecu.toId), hexId(function.ecu.fromId), function.did.uppercase(Locale.ROOT)),
            style = type.label,
            color = scheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
        )
        if (function.cable == ExpertCable.MULTIMEDIA) Text(stringResource(R.string.expert_cable_multimedia), style = type.label, color = scheme.tertiary)
        if (!card.supported) Text(stringResource(R.string.expert_not_for_car), style = type.label, color = scheme.error)
        val canEdit = enabled && card.supported && card.record != null
        for (field in function.fields) FieldRow(card, field, canEdit) { onIntent(ExpertIntent.Pick(key, field.key, it)) }
        if (card.record == null) Text(stringResource(R.string.expert_not_read), style = type.label, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            FilledTonalButton({ onIntent(ExpertIntent.Read(key)) }, enabled = enabled && card.supported) { Text(stringResource(R.string.expert_read)) }
            for (preset in function.presets) {
                OutlinedButton({ onIntent(ExpertIntent.Preset(key, preset.key)) }, enabled = canEdit) { Text(stringResource(label(preset.key))) }
            }
            Button({ onIntent(ExpertIntent.Write(key)) }, enabled = canEdit && card.changes.isNotEmpty()) { Text(stringResource(R.string.expert_write)) }
        }
        StatusText(card.status)
    }
}

/** A setting: a switch for present / not present, a list for more values, the value as text if it can't be changed. */
@Composable
private fun FieldRow(card: ExpertCard, field: ExpertField, enabled: Boolean, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val value = card.value(field)
    val changed = field.key in card.changes
    val name = stringResource(label(field.key))
    val color = if (changed) scheme.primary else scheme.onSurface
    when {
        field.writable && field.options.size == 2 -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = ModernTheme.type.body, color = color)
            Switch(checked = value == field.options[1].value, onCheckedChange = { onPick(field.options[if (it) 1 else 0].value) }, enabled = enabled)
        }

        field.writable -> Column {
            ModernSelect(name, field.options.map { optionText(it) }, field.options.indexOfFirst { it.value == value }.takeIf { it >= 0 }, onSelect = {
                if (enabled) onPick(field.options[it].value)
            }, Modifier.fillMaxWidth())
            val picked = field.options.firstOrNull { it.value == value }
            if (picked?.dangerous == true) Text(stringResource(dangerText(field.key)), style = ModernTheme.type.label, color = scheme.error)
        }

        else -> Row {
            Text(name, Modifier.weight(1f), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
            Text(
                field.options.firstOrNull {
                    it.value == value
                }?.let { optionText(it) } ?: value?.toString() ?: "–",
                style = ModernTheme.type.label,
                color = color,
            )
        }
    }
}

@Composable
private fun BackupList(state: ExpertState, onIntent: (ExpertIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
        Text(stringResource(R.string.expert_backups), style = type.title, color = scheme.onSurface)
        StatusText(state.backupStatus)
        if (state.backups.isEmpty()) Text(stringResource(R.string.expert_no_backups), style = type.body, color = scheme.onSurfaceVariant)
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        for (backup in state.backups) {
            Row(
                Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ExpertFunctions.find(backup.function)?.let {
                            stringResource(label(it.key))
                        } ?: backup.function,
                        style = type.cardTitle,
                        color = scheme.onSurface,
                    )
                    Text(format.format(Date(backup.timeMs)), style = type.label, color = scheme.onSurfaceVariant)
                    val restored = if (backup.restored) " · " + stringResource(R.string.expert_restored) else ""
                    Text("${backup.before} → ${backup.after}$restored", style = type.label, color = scheme.onSurfaceVariant, fontFamily = FontFamily.Monospace)
                }
                TextButton({ onIntent(ExpertIntent.Restore(backup)) }, enabled = !state.busy) { Text(stringResource(R.string.expert_restore)) }
            }
        }
    }
}

@Composable
private fun StatusText(status: ExpertStatus) {
    val scheme = MaterialTheme.colorScheme
    val text = when (status) {
        ExpertStatus.Idle -> return
        ExpertStatus.Busy -> stringResource(R.string.expert_status_busy)
        ExpertStatus.Read -> stringResource(R.string.expert_status_read)
        ExpertStatus.Written -> stringResource(R.string.expert_status_written)
        ExpertStatus.Unchanged -> stringResource(R.string.expert_status_unchanged)
        ExpertStatus.Restored -> stringResource(R.string.expert_status_restored)
        is ExpertStatus.Failed -> stringResource(R.string.expert_status_failed, status.reason)
    }
    Text(text, style = ModernTheme.type.label, color = if (status is ExpertStatus.Failed) scheme.error else scheme.primary)
}

/** The changes (old → new, warnings of dangerous values) and the records, or the backup to restore. */
@Composable
private fun ConfirmDialog(pending: PendingWrite, state: ExpertState, onIntent: (ExpertIntent) -> Unit) {
    val text: @Composable () -> Unit
    val ecuName: String
    when (pending) {
        is PendingWrite.Function -> {
            val card = state.cards.first { it.function.key == pending.key }
            val record = card.record.orEmpty()
            val after = card.function.fields.filter { it.key in card.changes }.fold(record) { r, f -> f.bits.write(r, card.changes.getValue(f.key)) }
            ecuName = card.function.ecu.name
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (field in card.function.fields.filter { it.key in card.changes }) {
                        val old = field.options.firstOrNull { it.value == card.current(field) }
                        val new = field.options.first { it.value == card.changes[field.key] }
                        Text(
                            stringResource(
                                R.string.expert_confirm_change,
                                stringResource(label(field.key)),
                                old?.let {
                                    optionText(it)
                                }.orEmpty(),
                                optionText(new),
                            ),
                        )
                        if (new.dangerous) Text(stringResource(dangerText(field.key)), color = MaterialTheme.colorScheme.error)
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
        confirmButton = { TextButton({ onIntent(ExpertIntent.Confirm) }) { Text(stringResource(R.string.expert_write)) } },
        dismissButton = { TextButton({ onIntent(ExpertIntent.Cancel) }) { Text(stringResource(R.string.expert_cancel)) } },
        title = { Text(stringResource(R.string.expert_confirm_title, ecuName)) },
        text = text,
    )
}

private fun previewState(): ExpertState {
    val tcu = ExpertFunctions.TCU_SERVICES
    val rlink = ExpertFunctions.R_LINK_PROJECTION
    return ExpertState(
        cards = listOf(
            ExpertCard(tcu, supported = true, record = ExpertConfigUseCase.bytes("0000100000"), status = ExpertStatus.Read),
            ExpertCard(rlink, supported = true, record = ExpertConfigUseCase.bytes("24"), edits = mapOf(ExpertFunctions.ANDROID_AUTO to 1)),
        ),
        backups = listOf(ExpertBackup("1", PREVIEW_TIME_MS, rlink.key, rlink.ecu, rlink.did, before = "24", after = "c4")),
    )
}

@PreviewAll
@Composable
private fun ExpertScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { ExpertScreen(previewState(), onIntent = {}) }
}

private const val PREVIEW_TIME_MS = 1_765_000_000_000L
