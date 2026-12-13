package lu.fisch.canze.ui.onboarding

import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.R
import lu.fisch.canze.data.settings.AndroidDongleFinder
import lu.fisch.canze.devices.transport.BleTransport
import lu.fisch.canze.devices.transport.UsbTransport
import lu.fisch.canze.devices.transport.WifiTransport
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.DeviceTypes
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.settings.ChoiceSetting
import lu.fisch.canze.ui.settings.SettingsDialogs
import lu.fisch.canze.ui.settings.SettingsEffect
import lu.fisch.canze.ui.settings.SettingsIntent
import lu.fisch.canze.ui.settings.SettingsViewModel
import lu.fisch.canze.ui.settings.settingsViewModel
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** A way to connect, as the connection step lists it. */
@Immutable
data class ConnectionOption(val kind: Kind, val value: String, val name: String, val detail: String) {
    enum class Kind { BLUETOOTH, BLE, SEARCH_BLE, WIFI, USB, PAIR_NEW }
}

/** The settings' device list for the connection step: the dongles found first, then the other ways (no HTTP gateway, an expert setting). */
@Immutable
data class ConnectionOptions(val found: List<ConnectionOption>, val other: List<ConnectionOption>, val pairNew: ConnectionOption?) {
    companion object {
        fun of(devices: List<SettingChoice>): ConnectionOptions {
            val options = devices.mapNotNull(::optionOf)
            val found = options.filter { it.kind == ConnectionOption.Kind.BLUETOOTH || it.kind == ConnectionOption.Kind.BLE }
            val pairNew = options.firstOrNull { it.kind == ConnectionOption.Kind.PAIR_NEW }
            return ConnectionOptions(found, options - found.toSet() - listOfNotNull(pairNew).toSet(), pairNew)
        }

        private fun optionOf(choice: SettingChoice): ConnectionOption? {
            val lines = choice.label.split('\n')
            val name = lines.first().trim()
            val detail = lines.getOrNull(1)?.trim().orEmpty()
            val value = choice.value
            val kind = when {
                value == DeviceTypes.HTTP_GATEWAY -> return null
                value == SettingsViewModel.VALUE_SCAN_BLE -> ConnectionOption.Kind.SEARCH_BLE
                value == SettingsViewModel.VALUE_PAIR_NEW -> ConnectionOption.Kind.PAIR_NEW
                value.startsWith(WifiTransport.ADDRESS_PREFIX) -> ConnectionOption.Kind.WIFI
                value.startsWith(UsbTransport.ADDRESS_PREFIX) -> ConnectionOption.Kind.USB
                value.startsWith(BleTransport.ADDRESS_PREFIX) -> ConnectionOption.Kind.BLE
                else -> ConnectionOption.Kind.BLUETOOTH
            }
            // the BLE entry is labelled "name (BLE)"
            val shownName = if (kind == ConnectionOption.Kind.BLE) name.removeSuffix("(BLE)").trim() else name
            return ConnectionOption(kind, value, shownName, detail)
        }
    }
}

/**
 * Step 3: the dongles of the settings' device list, picked through the settings' ViewModel (it
 * stores address and type, scans for BLE dongles); Continue saves the name as the settings' Done does.
 */
@Composable
internal fun OnboardingConnectionRoute(
    onIntent: (OnboardingIntent) -> Unit,
    modifier: Modifier = Modifier,
    settings: SettingsViewModel = LocalContext.current.applicationContext.let { context ->
        viewModel(key = "onboarding-connection") { settingsViewModel(context) }
    },
) {
    val context = LocalContext.current
    val state by settings.state.collectAsStateWithLifecycle()
    val saved by rememberUpdatedState { onIntent(OnboardingIntent.ConnectionDone(dongle = true)) }
    val later by rememberUpdatedState { onIntent(OnboardingIntent.ConnectionDone(dongle = false)) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        settings.onIntent(SettingsIntent.BluetoothRequestDone)
    }
    val scanPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        settings.onIntent(SettingsIntent.ScanPermissionResult(results.isNotEmpty() && results.values.all { it }))
    }
    // back from Android's Bluetooth settings (a new pairing): list the paired dongles again
    LifecycleResumeEffect(settings) {
        settings.onIntent(SettingsIntent.BluetoothRequestDone)
        onPauseOrDispose { }
    }
    LaunchedEffect(settings) {
        settings.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.Close -> saved()

                SettingsEffect.RequestEnableBluetooth -> try {
                    enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (e: ActivityNotFoundException) {
                    AppLog.d("Cannot ask to switch Bluetooth on: " + e.message)
                } catch (e: SecurityException) {
                    AppLog.d("Cannot ask to switch Bluetooth on: " + e.message)
                }

                SettingsEffect.RequestScanPermission -> scanPermission.launch(AndroidDongleFinder.scanPermissions())

                SettingsEffect.OpenBluetoothSettings -> context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

                SettingsEffect.OpenCustomButtons, SettingsEffect.ApplyAppearance -> Unit
            }
        }
    }
    OnboardingConnectionStep(
        options = ConnectionOptions.of(state.devices),
        picked = picked,
        onPick = { option ->
            settings.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, option.value))
            if (option.kind != ConnectionOption.Kind.SEARCH_BLE && option.kind != ConnectionOption.Kind.PAIR_NEW) picked = option.value
        },
        onBack = { onIntent(OnboardingIntent.Back) },
        onLater = later,
        onFinish = { settings.onIntent(SettingsIntent.Done) },
        modifier = modifier,
    )
    // only the BLE scan list of the settings' dialogs (the list dialogs are the rows above)
    SettingsDialogs(state.copy(dialog = null), choices = emptyMap()) { intent ->
        if (intent is SettingsIntent.PickBleDongle) state.bleScan?.dongles?.getOrNull(intent.index)?.let { picked = it.value }
        settings.onIntent(intent)
    }
}

@Composable
internal fun OnboardingConnectionStep(
    options: ConnectionOptions,
    picked: String?,
    onPick: (ConnectionOption) -> Unit,
    onBack: () -> Unit,
    onLater: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingStepLayout(
        step = OnboardingStep.CONNECTION,
        icon = R.drawable.ic_plug,
        title = stringResource(R.string.onboarding_connection_title),
        text = stringResource(R.string.onboarding_connection_text),
        start = StepButton(stringResource(R.string.onboarding_later), onLater),
        end = StepButton(stringResource(R.string.onboarding_continue), onFinish, enabled = picked != null),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OnboardingDimens.rowGap)) {
            GroupLabel(stringResource(R.string.onboarding_group_found))
            if (options.found.isEmpty()) {
                Text(
                    stringResource(R.string.onboarding_none_found),
                    Modifier.padding(horizontal = OnboardingDimens.groupLabelPadding),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            options.found.forEach { ConnectionRow(it, it.value == picked, onPick) }
            GroupLabel(stringResource(R.string.onboarding_group_other))
            options.other.forEach { ConnectionRow(it, it.value == picked, onPick) }
            options.pairNew?.let { pairNew ->
                TextButton({ onPick(pairNew) }, Modifier.heightIn(min = OnboardingDimens.minTouch)) {
                    Text(stringResource(R.string.onboarding_pair_new))
                }
            }
        }
    }
}

@Composable
internal fun ConnectionRow(option: ConnectionOption, selected: Boolean, onPick: (ConnectionOption) -> Unit) {
    val (name, detail) = when (option.kind) {
        ConnectionOption.Kind.BLUETOOTH -> option.name to stringResource(R.string.onboarding_paired, option.detail)
        ConnectionOption.Kind.BLE -> option.name to stringResource(R.string.onboarding_ble, option.detail)
        ConnectionOption.Kind.SEARCH_BLE -> stringResource(R.string.onboarding_search_ble) to stringResource(R.string.onboarding_search_ble_text)
        ConnectionOption.Kind.WIFI -> stringResource(R.string.onboarding_wifi) to option.detail
        ConnectionOption.Kind.USB -> stringResource(R.string.onboarding_usb) to option.name
        ConnectionOption.Kind.PAIR_NEW -> stringResource(R.string.onboarding_pair_new) to ""
    }
    val icon = when (option.kind) {
        ConnectionOption.Kind.BLUETOOTH, ConnectionOption.Kind.PAIR_NEW -> R.drawable.ic_bluetooth
        ConnectionOption.Kind.BLE, ConnectionOption.Kind.SEARCH_BLE -> R.drawable.ic_bluetooth_search
        ConnectionOption.Kind.WIFI -> R.drawable.ic_wifi
        ConnectionOption.Kind.USB -> R.drawable.ic_usb
    }
    ChoiceRow(
        title = name,
        detail = detail,
        selected = selected,
        onClick = { onPick(option) },
        leading = { IconBadge(painterResource(icon), selected) },
        modifier = Modifier.fillMaxWidth(),
    )
}

private val PREVIEW_DEVICES = listOf(
    SettingChoice("KONNWEI\n00:11:22:33:44:55", "00:11:22:33:44:55"),
    SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
    SettingChoice("Vgate iCar Pro (BLE)\nAA:BB:CC:DD:EE:FF", "BLE:AA:BB:CC:DD:EE:FF"),
    SettingChoice("+ Scan for BLE dongles…\n", SettingsViewModel.VALUE_SCAN_BLE),
    SettingChoice("+ Pair new Bluetooth device…\n", SettingsViewModel.VALUE_PAIR_NEW),
    SettingChoice("USB: 0x0403/0x6001 (Port 0)\nFtdiSerialDriver", "USB:1002:0"),
)

@PreviewAll
@Composable
private fun OnboardingConnectionStepPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        OnboardingConnectionStep(ConnectionOptions.of(PREVIEW_DEVICES), "BLE:AA:BB:CC:DD:EE:FF", {}, {}, {}, {})
    }
}

@PreviewAll
@Composable
private fun OnboardingConnectionEmptyPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        OnboardingConnectionStep(ConnectionOptions.of(PREVIEW_DEVICES.drop(3)), null, {}, {}, {}, {})
    }
}
