package lu.fisch.canze.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.onboarding.CAR_GROUPS
import lu.fisch.canze.ui.onboarding.ConnectionOptions
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The settings in the modern style (canvas "CanZE redesign", row "Settings and menu"): grouped cards,
 * short choices inline, the car, the dongle, the limits and the start screen in bottom sheets.
 */
@Composable
fun ModernSettingsScreen(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var clearCache by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = scheme.surface, contentColor = scheme.onSurface) {
        LazyColumn(state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = SettingsDimens.outer)) {
            item { CarAndDongle(state, onCar = { sheet = SettingsSheet.CAR }, onDongle = { sheet = SettingsSheet.DONGLE }) }
            item { SectionLabel(R.string.settings_group_appearance) }
            item { AppearanceGroup(state, onIntent) }
            item { SectionLabel(R.string.settings_group_driving) }
            item { DrivingGroup(state, onIntent, onLimits = { sheet = SettingsSheet.LIMITS }) }
            item { SectionLabel(R.string.settings_group_start) }
            item { StartGroup(state, onIntent, onStartup = { sheet = SettingsSheet.STARTUP }) }
            item { SectionLabel(R.string.settings_group_connection) }
            item { ConnectionGroup(state, onIntent) }
            item { SectionLabel(R.string.settings_group_troubleshooting) }
            item { TroubleshootingGroup(state, onIntent, onClearCache = { clearCache = true }) }
            item { SectionLabel(R.string.settings_group_about) }
            item { SettingsGroup({ GroupRow(it, R.drawable.ic_help, state.versionInfo.ifEmpty { stringResource(R.string.version) }) }) }
        }
    }
    sheet?.let { ModernSettingsSheet(it, state, onIntent) { sheet = null } }
    if (clearCache) {
        ClearCacheDialog(
            onConfirm = {
                clearCache = false
                onIntent(SettingsIntent.ClearCache)
            },
            onDismiss = { clearCache = false },
        )
    }
    ModernSettingsDialogs(state, onIntent)
}

/** The address and storage dialogs of the classic screen; the switch warnings in the modern style. */
@Composable
private fun ModernSettingsDialogs(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val dialog = state.dialog
    if (dialog == SettingsDialog.SafeModeWarning || dialog == SettingsDialog.BackgroundModeWarning) {
        ModernWarning(dialog, onIntent)
        SettingsDialogs(state.copy(dialog = null), settingsChoices(state), onIntent)
    } else {
        SettingsDialogs(state, settingsChoices(state), onIntent)
    }
}

@Composable
private fun SectionLabel(text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(start = SettingsDimens.rowPadding, top = SettingsDimens.labelTop, bottom = SettingsDimens.labelBottom),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** The car and the dongle as two big tiles on top. */
@Composable
private fun CarAndDongle(state: SettingsState, onCar: () -> Unit, onDongle: () -> Unit) {
    val car = CAR_GROUPS.flatMap { it.second }.firstOrNull { it.car == state.carModel }
    val carDetail = when {
        car == null -> stringResource(R.string.settings_tap_to_pick)
        car.detailRes != 0 -> stringResource(car.detailRes)
        else -> car.detail
    } + if (state.miles) " · mi" else " · km"
    val chosen = state.devices.firstOrNull { it.value == state.device }
    val dongle = chosen?.let { ConnectionOptions.of(listOf(it)).let { options -> (options.found + options.other).firstOrNull() } }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(SettingsDimens.gap)) {
        SummaryTile(
            R.drawable.ic_car,
            stringResource(R.string.settings_car),
            car?.name ?: stringResource(R.string.settings_not_chosen),
            carDetail,
            RoundedCornerShape(SettingsDimens.outer, SettingsDimens.inner, SettingsDimens.inner, SettingsDimens.outer),
            onCar,
            Modifier.weight(1f),
        )
        SummaryTile(
            R.drawable.ic_bluetooth_search,
            stringResource(R.string.settings_dongle),
            dongle?.name ?: chosen?.label?.substringBefore('\n') ?: stringResource(R.string.settings_not_chosen),
            dongle?.detail ?: if (chosen == null) stringResource(R.string.settings_tap_to_pick) else state.deviceType,
            RoundedCornerShape(SettingsDimens.inner, SettingsDimens.outer, SettingsDimens.outer, SettingsDimens.inner),
            onDongle,
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryTile(
    @DrawableRes icon: Int,
    label: String,
    name: String,
    detail: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.clip(shape).background(scheme.surfaceContainer).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(SettingsDimens.tile).clip(RoundedCornerShape(SettingsDimens.tileCorner)).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = scheme.onPrimaryContainer)
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The bottom sheets of the modern settings, in place of the list dialogs. */
internal enum class SettingsSheet { CAR, DONGLE, LIMITS, STARTUP }

/** Sizes of the modern settings (canvas "CanZE redesign", row "Settings and menu"). */
internal object SettingsDimens {
    val outer = 24.dp
    val inner = 6.dp
    val gap = 3.dp
    val rowPadding = 16.dp
    val rowVertical = 12.dp
    val tile = 40.dp
    val tileCorner = 12.dp
    val textGap = 2.dp
    val labelTop = 20.dp
    val labelBottom = 8.dp
    val minTouch = 48.dp
    val bar = 10.dp
}

internal val modernPreviewState = SettingsState(
    devices = listOf(
        SettingChoice("HTTP Gateway\n-", "Http"),
        SettingChoice("Vgate iCar Pro (BLE)\nAA:BB:CC:DD:EE:FF", "BLE:AA:BB:CC:DD:EE:FF"),
        SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
        SettingChoice("+ Scan for BLE dongles…\n", SettingsViewModel.VALUE_SCAN_BLE),
    ),
    device = "BLE:AA:BB:CC:DD:EE:FF",
    isotpFields = true,
    carModel = CarInfo.CAR_X10PH2.toInt(),
    startupChoices = listOf(SettingChoice("Home", "tab:main")),
    startup = "tab:main",
    uiStyle = UiStyle.MODERN,
    versionInfo = "CanZE 0.0.5 · build 5000",
)

@PreviewAll
@Composable
private fun ModernSettingsScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { ModernSettingsScreen(modernPreviewState, onIntent = {}) }
}
