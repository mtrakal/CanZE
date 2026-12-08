package lu.fisch.canze.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import lu.fisch.canze.R
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.components.SettingChoiceDialog
import lu.fisch.canze.ui.components.SettingListDialog
import lu.fisch.canze.ui.components.SettingMessageDialog
import lu.fisch.canze.ui.components.SettingTextDialog
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The dialog of [SettingsState.dialog] and the BLE scan dialog. */
@Composable
internal fun SettingsDialogs(state: SettingsState, choices: Map<ChoiceSetting, List<SettingChoice>>, onIntent: (SettingsIntent) -> Unit) {
    val dismiss = { onIntent(SettingsIntent.DismissDialog) }
    when (val dialog = state.dialog) {
        is SettingsDialog.Choice -> {
            val entries = choices.getValue(dialog.setting)
            val value = state.valueOf(dialog.setting)
            SettingChoiceDialog(
                title = stringResource(choiceTitle(dialog.setting)),
                entries = entries.map { it.label },
                selected = entries.indexOfFirst { it.value == value },
                onPick = { onIntent(SettingsIntent.Pick(dialog.setting, entries[it].value)) },
                onDismiss = dismiss,
            )
        }

        SettingsDialog.DeviceAddress -> SettingTextDialog(
            stringResource(R.string.label_DeviceAddress),
            state.deviceAddress,
            onConfirm = { onIntent(SettingsIntent.SetDeviceAddress(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.SafeModeWarning, SettingsDialog.BackgroundModeWarning, is SettingsDialog.NoStorage -> SettingsWarning(dialog, onIntent)

        null -> Unit
    }
    state.bleScan?.let { scan ->
        SettingListDialog(
            title = if (scan.searching) "Searching BLE dongles…" else "BLE dongles found: " + scan.dongles.size,
            entries = scan.dongles.map { it.label },
            onPick = { onIntent(SettingsIntent.PickBleDongle(it)) },
            onDismiss = { onIntent(SettingsIntent.CancelBleScan) },
        )
    }
}

/** The warnings of the switches; back or a tap outside closes them and keeps the switch as it is. */
@Composable
private fun SettingsWarning(dialog: SettingsDialog, onIntent: (SettingsIntent) -> Unit) {
    val dismiss = { onIntent(SettingsIntent.DismissDialog) }
    val yes = { onIntent(SettingsIntent.AnswerWarning(yes = true)) }
    val no = { onIntent(SettingsIntent.AnswerWarning(yes = false)) }
    val fontScale = LocalDensity.current.fontScale
    when (dialog) {
        SettingsDialog.SafeModeWarning -> {
            // narrow screens get short buttons (the width in dp scaled by the font scale, as before)
            val narrow = windowWidthDp() * fontScale <= NARROW_DP
            SettingMessageDialog(
                title = stringResource(R.string.prompt_Attention),
                message = AnnotatedString(stringResource(R.string.prompt_WarningDriving)),
                confirm = stringResource(if (narrow) R.string.default_Yes else R.string.prompt_YesIKnow),
                onConfirm = yes,
                onDismiss = dismiss,
                dismiss = stringResource(if (narrow) R.string.default_No else R.string.prompt_NoSecureWay),
                onDismissButton = no,
            )
        }

        SettingsDialog.BackgroundModeWarning -> {
            // here the old screen divided by the font scale
            val narrow = windowWidthDp() / fontScale <= NARROW_DP
            SettingMessageDialog(
                title = BACKGROUND_MODE_TITLE,
                message = AnnotatedString.fromHtml(stringResource(R.string.prompt_BluetoothOn)),
                confirm = stringResource(if (narrow) R.string.default_Yes else R.string.prompt_YesIKnow),
                onConfirm = yes,
                onDismiss = dismiss,
                dismiss = stringResource(if (narrow) R.string.default_No else R.string.prompt_NoThanks),
                onDismissButton = no,
            )
        }

        is SettingsDialog.NoStorage -> SettingMessageDialog(
            title = stringResource(R.string.prompt_Sorry),
            message = AnnotatedString.fromHtml(stringResource(R.string.prompt_NoSd)),
            confirm = OK,
            onConfirm = yes,
            onDismiss = dismiss,
        )

        is SettingsDialog.Choice, SettingsDialog.DeviceAddress -> Unit
    }
}

private fun choiceTitle(setting: ChoiceSetting): Int = when (setting) {
    ChoiceSetting.DEVICE -> R.string.label_RemoteDevice
    ChoiceSetting.CAR_MODEL -> R.string.label_CarModel
    ChoiceSetting.THEME -> R.string.label_Theme
    ChoiceSetting.UI_STYLE -> R.string.label_UiStyle
    ChoiceSetting.TOAST_LEVEL -> R.string.label_LogLevel
    ChoiceSetting.STARTUP -> R.string.label_StartupActivity
    ChoiceSetting.ECO_LIMIT -> R.string.label_EcoLimit
    ChoiceSetting.HIGH_LIMIT -> R.string.label_HighLimit
}

@Composable
@ReadOnlyComposable
private fun windowWidthDp(): Float = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value }

/** Up to this width (dp) the warnings show "Yes" / "No". */
private const val NARROW_DP = 480f
private const val BACKGROUND_MODE_TITLE = "ATTENTION"
private const val OK = "OK"

@PreviewAll
@Composable
private fun SettingsSafeModeWarningPreview() = CanzePreview(showWholeScreen = true) {
    SettingsDialogs(SettingsState(safeDrivingMode = false, dialog = SettingsDialog.SafeModeWarning), choices = emptyMap(), onIntent = {})
}

@PreviewAll
@Composable
private fun SettingsBleScanPreview() = CanzePreview(showWholeScreen = true) {
    val dongles = listOf(SettingChoice("Vgate iCar Pro (BLE)\nAA:BB:CC:DD:EE:FF", "BLE:AA:BB:CC:DD:EE:FF"))
    SettingsDialogs(SettingsState(bleScan = BleScanState(dongles, searching = false)), choices = emptyMap(), onIntent = {})
}
