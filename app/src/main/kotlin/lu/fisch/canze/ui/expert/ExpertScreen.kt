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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertCable
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.expert.ExpertField
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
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
        ExpertViewModel(container.expertConfigUseCase, container.expertBackups, container.currentCar(), dispatchers = container.dispatchers)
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
        state.cards.forEachIndexed { i, card ->
            val group = card.function.group
            if (group != null && group != state.cards.getOrNull(i - 1)?.function?.group) GroupHeading(group)
            FunctionCard(card, enabled = !state.busy, onIntent)
        }
        BackupList(state, onIntent)
    }
    state.pending?.let { ConfirmDialog(it, state, onIntent) }
    state.review?.let { ReviewDialog(it, onIntent) }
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
        FUNCTION_TEXTS[key]?.let { Text(stringResource(it), style = type.body, color = scheme.onSurfaceVariant) }
        Text(
            stringResource(R.string.expert_ecu, function.ecu.name, hexId(function.ecu.toId), hexId(function.ecu.fromId), function.did.uppercase(Locale.ROOT)),
            style = type.label,
            color = scheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
        )
        if (function.cable == ExpertCable.MULTIMEDIA) Text(stringResource(R.string.expert_cable_multimedia), style = type.label, color = scheme.tertiary)
        if (!card.supported) Text(stringResource(R.string.expert_not_for_car), style = type.label, color = scheme.error)
        CardChecks(card)
        val canEdit = enabled && card.supported && card.record != null && card.unknownFields.isEmpty()
        for (field in function.fields) FieldRow(card, field, canEdit) { onIntent(ExpertIntent.Pick(key, field.key, it)) }
        if (card.record == null) Text(stringResource(R.string.expert_not_read), style = type.label, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            FilledTonalButton({ onIntent(ExpertIntent.Read(key)) }, enabled = enabled && card.supported) { Text(stringResource(R.string.expert_read)) }
            for (preset in function.presets) {
                OutlinedButton({ onIntent(ExpertIntent.Preset(key, preset.key)) }, enabled = canEdit) { Text(stringResource(label(preset.key))) }
            }
            Button({ onIntent(ExpertIntent.Write(key)) }, enabled = canEdit && card.changes.isNotEmpty()) { Text(stringResource(R.string.expert_write)) }
        }
        StatusText(card.status, function.cable)
    }
}

/** The version of the ECU (checked or not) and the settings whose value is unknown, which block writing. */
@Composable
private fun CardChecks(card: ExpertCard) = Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
    val type = ModernTheme.type
    if (card.identified) {
        val ident = card.ident
        val text = when {
            ident == null -> stringResource(R.string.expert_version_unknown)
            card.verified -> stringResource(R.string.expert_version_verified, identText(ident))
            else -> stringResource(R.string.expert_version_unverified, identText(ident))
        }
        Text(text, style = type.label, color = if (card.verified) MaterialTheme.colorScheme.primary else DataColors.warning)
    }
    for (field in card.unknownFields) {
        Text(
            stringResource(R.string.expert_unknown_value, stringResource(label(field.key)), card.current(field) ?: 0),
            style = type.label,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** An ECU version as the DDT definitions list it: diagnostic version, supplier, software version, version. */
internal fun identText(ident: EcuIdent): String = listOf(ident.diagVersion, ident.supplier, ident.soft, ident.version).joinToString(" / ")

/** The heading and text shared by the functions of a group. */
@Composable
private fun GroupHeading(group: String) {
    Column(verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
        Text(stringResource(label(group)), style = ModernTheme.type.title, color = MaterialTheme.colorScheme.primary)
        GROUP_TEXTS[group]?.let { Text(stringResource(it), style = ModernTheme.type.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
        field.writable && field.options.map { it.key } == PRESENCE_KEYS -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = ModernTheme.type.body, color = color)
            Switch(checked = value == field.options[1].value, onCheckedChange = { onPick(field.options[if (it) 1 else 0].value) }, enabled = enabled)
        }

        field.writable && field.options.isNotEmpty() -> Column {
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
private fun StatusText(status: ExpertStatus, cable: ExpertCable = ExpertCable.STANDARD) {
    val scheme = MaterialTheme.colorScheme
    val text = when (status) {
        ExpertStatus.Idle -> return
        ExpertStatus.Busy -> stringResource(R.string.expert_status_busy)
        ExpertStatus.Read -> stringResource(R.string.expert_status_read)
        ExpertStatus.Written -> stringResource(R.string.expert_status_written)
        ExpertStatus.Unchanged -> stringResource(R.string.expert_status_unchanged)
        ExpertStatus.Restored -> stringResource(R.string.expert_status_restored)
        is ExpertStatus.Failed -> failedText(status.reason, cable)
    }
    Text(text, style = ModernTheme.type.label, color = if (status is ExpertStatus.Failed) scheme.error else scheme.primary)
}

/** A unit that does not answer at all gets a hint (the R-Link: the multimedia cable) instead of the raw ELM327 error. */
@Composable
@ReadOnlyComposable
private fun failedText(reason: String, cable: ExpertCable): String = when {
    NO_ANSWER !in reason -> stringResource(R.string.expert_status_failed, reason)
    cable == ExpertCable.MULTIMEDIA -> stringResource(R.string.expert_no_answer_multimedia)
    else -> stringResource(R.string.expert_no_answer)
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

/** Only present / not present is a switch; other pairs (standard / tuned, km / miles) are a list that names both values. */
private val PRESENCE_KEYS = listOf("not_present", "present")

/** The ELM327 answer when no unit replies to a request. */
private const val NO_ANSWER = "NODATA"
