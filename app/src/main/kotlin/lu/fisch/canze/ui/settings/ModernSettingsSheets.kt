package lu.fisch.canze.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import lu.fisch.canze.R
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.settings.DeviceTypes
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.components.HoistedSlider
import lu.fisch.canze.ui.onboarding.CAR_GROUPS
import lu.fisch.canze.ui.onboarding.ChoiceRow
import lu.fisch.canze.ui.onboarding.ConnectionOption
import lu.fisch.canze.ui.onboarding.ConnectionOptions
import lu.fisch.canze.ui.onboarding.ConnectionRow
import lu.fisch.canze.ui.onboarding.GroupLabel
import lu.fisch.canze.ui.onboarding.IconBadge
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** [sheet] as a modal bottom sheet; a pick stores at once and closes it (the BLE scan and pairing keep it open). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModernSettingsSheet(sheet: SettingsSheet, state: SettingsState, onIntent: (SettingsIntent) -> Unit, onClose: () -> Unit) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = SettingsDimens.outer)) {
            val pick = { setting: ChoiceSetting, value: String ->
                onIntent(SettingsIntent.Pick(setting, value))
                onClose()
            }
            when (sheet) {
                SettingsSheet.CAR -> CarSheet(state.carModel) { pick(ChoiceSetting.CAR_MODEL, it.toString()) }
                SettingsSheet.DONGLE -> DongleSheet(state, onIntent, onClose)
                SettingsSheet.LIMITS -> LimitsSheet(state.ecoLimitKw, state.highLimitKw, onIntent, onClose)
                SettingsSheet.STARTUP -> StartupSheet(state.startupChoices, state.startup) { pick(ChoiceSetting.STARTUP, it) }
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, text: String? = null) {
    Column(Modifier.padding(start = SettingsDimens.outer, end = SettingsDimens.outer, bottom = SettingsDimens.rowVertical)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The onboarding's car list. */
@Composable
internal fun CarSheet(car: Int, onPick: (Int) -> Unit) {
    Column {
        SheetTitle(stringResource(R.string.settings_car))
        Column(Modifier.padding(horizontal = SettingsDimens.rowPadding), verticalArrangement = Arrangement.spacedBy(SettingsDimens.inner)) {
            CAR_GROUPS.forEach { (group, cars) ->
                GroupLabel(stringResource(group))
                cars.forEach { option ->
                    ChoiceRow(
                        title = option.name,
                        detail = if (option.detailRes != 0) stringResource(option.detailRes) else option.detail,
                        selected = option.car == car,
                        onClick = { onPick(option.car) },
                        leading = { RadioButton(selected = option.car == car, onClick = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The onboarding's dongle list, plus the HTTP gateway and the address for the experts. */
@Composable
internal fun DongleSheet(state: SettingsState, onIntent: (SettingsIntent) -> Unit, onClose: () -> Unit) {
    Column {
        val options = ConnectionOptions.of(state.devices)
        val pick = { option: ConnectionOption ->
            onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, option.value))
            if (option.kind != ConnectionOption.Kind.SEARCH_BLE && option.kind != ConnectionOption.Kind.PAIR_NEW) onClose()
        }
        SheetTitle(stringResource(R.string.settings_dongle), stringResource(R.string.settings_dongle_text))
        Column(Modifier.padding(horizontal = SettingsDimens.rowPadding), verticalArrangement = Arrangement.spacedBy(SettingsDimens.inner)) {
            if (options.found.isNotEmpty()) GroupLabel(stringResource(R.string.onboarding_group_found))
            options.found.forEach { ConnectionRow(it, it.value == state.device, pick) }
            GroupLabel(stringResource(R.string.onboarding_group_other))
            options.other.forEach { ConnectionRow(it, it.value == state.device, pick) }
            options.pairNew?.let { pairNew ->
                TextButton({ pick(pairNew) }, Modifier.heightIn(min = SettingsDimens.minTouch)) { Text(stringResource(R.string.onboarding_pair_new)) }
            }
            GroupLabel(stringResource(R.string.settings_expert))
            state.devices.firstOrNull { it.value == DeviceTypes.HTTP_GATEWAY }?.let { http ->
                val selected = state.device == http.value
                ChoiceRow(
                    title = stringResource(R.string.settings_http),
                    detail = http.label.substringAfter('\n'),
                    selected = selected,
                    onClick = {
                        onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, http.value))
                        onClose()
                    },
                    leading = { IconBadge(painterResource(R.drawable.ic_settings), selected) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.deviceAddressEnabled) {
                ChoiceRow(
                    title = stringResource(R.string.settings_address),
                    detail = state.deviceAddress,
                    selected = false,
                    onClick = {
                        onClose()
                        onIntent(SettingsIntent.OpenDialog(SettingsDialog.DeviceAddress))
                    },
                    leading = { IconBadge(painterResource(R.drawable.ic_plug), selected = false) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Two sliders in steps of 5 kW; Done stores both. */
@Composable
internal fun LimitsSheet(ecoKw: Int, highKw: Int, onIntent: (SettingsIntent) -> Unit, onClose: () -> Unit) {
    Column {
        var eco by remember { mutableFloatStateOf(ecoKw.toFloat()) }
        var high by remember { mutableFloatStateOf(highKw.toFloat()) }
        val defaults = EcoThresholds.DEFAULT
        SheetTitle(stringResource(R.string.settings_limits), stringResource(R.string.settings_limits_sheet_text))
        Column(Modifier.padding(horizontal = SettingsDimens.outer), verticalArrangement = Arrangement.spacedBy(SettingsDimens.rowVertical)) {
            LimitsBar(eco.toInt(), high.toInt())
            listOf(
                Triple(R.string.settings_eco_up_to, EcoThresholds.ECO_RANGE, eco) to { v: Float -> eco = v },
                Triple(R.string.settings_high_from, EcoThresholds.HIGH_RANGE, high) to { v: Float -> high = v },
            ).forEach { (slider, onChange) ->
                val (label, range, value) = slider
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.settings_kw, value.toInt()), style = MaterialTheme.typography.titleLarge)
                }
                HoistedSlider(
                    value = value,
                    onValueChange = onChange,
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    steps = (range.last - range.first) / KW_STEP - 1,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({
                    eco = defaults.ecoLimitKw.toFloat()
                    high = defaults.highLimitKw.toFloat()
                }) { Text(stringResource(R.string.settings_reset_limits, defaults.ecoLimitKw, defaults.highLimitKw)) }
                Spacer(Modifier.weight(1f))
                Button({
                    onIntent(SettingsIntent.Pick(ChoiceSetting.ECO_LIMIT, eco.toInt().toString()))
                    onIntent(SettingsIntent.Pick(ChoiceSetting.HIGH_LIMIT, high.toInt().toString()))
                    onClose()
                }) { Text(stringResource(R.string.settings_done)) }
            }
        }
    }
}

private const val KW_STEP = 5

/** The screens to start with. */
@Composable
internal fun StartupSheet(choices: List<SettingChoice>, selected: String?, onPick: (String) -> Unit) {
    Column {
        SheetTitle(stringResource(R.string.settings_start_with))
        Column(Modifier.padding(horizontal = SettingsDimens.rowPadding), verticalArrangement = Arrangement.spacedBy(SettingsDimens.inner)) {
            choices.forEach { choice ->
                ChoiceRow(
                    title = choice.label,
                    detail = "",
                    selected = choice.value == selected,
                    onClick = { onPick(choice.value) },
                    leading = { RadioButton(selected = choice.value == selected, onClick = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The warnings of the switches in the modern style: the safe choice is the filled button. */
@Composable
internal fun ModernWarning(dialog: SettingsDialog, onIntent: (SettingsIntent) -> Unit) {
    val safe = dialog == SettingsDialog.SafeModeWarning
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = { onIntent(SettingsIntent.DismissDialog) },
        icon = { Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = scheme.error) },
        title = { Text(stringResource(if (safe) R.string.settings_safe_off_title else R.string.settings_background_title)) },
        text = {
            Text(
                if (safe) {
                    AnnotatedString(stringResource(R.string.settings_safe_off_text))
                } else {
                    AnnotatedString.fromHtml(stringResource(R.string.prompt_BluetoothOn))
                },
            )
        },
        // "yes" keeps what the user switched, "no" switches it back
        dismissButton = {
            TextButton({ onIntent(SettingsIntent.AnswerWarning(yes = true)) }) {
                Text(stringResource(if (safe) R.string.settings_turn_off else R.string.settings_keep), color = if (safe) scheme.error else scheme.primary)
            }
        },
        confirmButton = {
            Button({ onIntent(SettingsIntent.AnswerWarning(yes = false)) }) {
                Text(stringResource(if (safe) R.string.settings_keep_on else R.string.settings_no_thanks))
            }
        },
    )
}

/** Clear cached data asks first. */
@Composable
internal fun ClearCacheDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
        title = { Text(stringResource(R.string.settings_clear_cache_title)) },
        text = { Text(stringResource(R.string.settings_clear_cache_text)) },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.settings_clear), color = MaterialTheme.colorScheme.error) } },
    )
}

@PreviewAll
@Composable
private fun LimitsSheetPreview() = CanzePreview {
    ModernTheme { Column { LimitsSheet(15, 40, {}, {}) } }
}

@PreviewAll
@Composable
private fun ModernWarningPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { ModernWarning(SettingsDialog.SafeModeWarning) {} }
}
