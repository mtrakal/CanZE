package lu.fisch.canze.ui.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import lu.fisch.canze.R
import lu.fisch.canze.devices.transport.BleTransport
import lu.fisch.canze.devices.transport.UsbTransport
import lu.fisch.canze.devices.transport.WifiTransport
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.settings.BleDongle
import lu.fisch.canze.domain.settings.BleScanFailedException
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.domain.settings.DeviceTypes
import lu.fisch.canze.domain.settings.DongleFinder
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.SettingKey
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsEditor
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.domain.settings.StartupScreens
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.mvi.MviViewModel

/** The lists of the settings screen (a `ListPreference` each). */
enum class ChoiceSetting {
    DEVICE,
    CAR_MODEL,
    THEME,
    UI_STYLE,
    TOAST_LEVEL,
    STARTUP,
    ECO_LIMIT,
    HIGH_LIMIT,
}

/** The switches of the settings screen (a `SwitchPreference` each, stored as soon as it changes). */
enum class SwitchSetting(val key: SettingKey.Flag) {
    ISOTP_FIELDS(SettingKeys.useIsotpFields),
    BACKGROUND_MODE(SettingKeys.backgroundMode),
    MILES(SettingKeys.useMiles),
    SAFE_DRIVING_MODE(SettingKeys.safeDrivingMode),
    DEBUG_LOG(SettingKeys.debugLog),
    FIELD_LOG(SettingKeys.fieldLog),
}

/** The dialog in front of the settings. */
@Immutable
sealed interface SettingsDialog {
    /** The entries of a list, the current one checked. */
    data class Choice(val setting: ChoiceSetting) : SettingsDialog

    /** Edit the device address. */
    data object DeviceAddress : SettingsDialog

    /** Safe driving mode switched off: "Yes, I know" keeps it off, "No" switches it on again. */
    data object SafeModeWarning : SettingsDialog

    /** Bluetooth background mode switched on: "Yes, I know" keeps it, "No thanks" switches it off. */
    data object BackgroundModeWarning : SettingsDialog

    /** A log switch without storage: "OK" switches it off. */
    data class NoStorage(val setting: SwitchSetting) : SettingsDialog
}

/** What the settings screen needs from the app besides the settings and the dongles. */
class SettingsAppInfo(
    /** "Version:… (type-branch) Build:…", the title of the info row. */
    val versionInfo: String,
    /** The external storage the logs go to is mounted. */
    val storageAvailable: () -> Boolean,
    /** Clears the cached field values (data file, database, fields); the settings are cleared by the ViewModel. */
    val clearCachedData: () -> Unit,
)

/** The BLE scan dialog: the dongles found so far (likely OBD dongles first). */
@Immutable
data class BleScanState(val dongles: List<SettingChoice> = emptyList(), val searching: Boolean = true)

@Immutable
data class SettingsState(
    val devices: List<SettingChoice> = emptyList(),
    /** The value of the chosen device entry; not stored (the name, address and type are). */
    val device: String? = null,
    val deviceAddress: String = "",
    val deviceAddressEnabled: Boolean = false,
    /** Always follows the chosen device; the list is disabled. */
    val deviceType: String = DeviceTypes.ELM_327,
    val isotpFields: Boolean = false,
    val backgroundMode: Boolean = false,
    val carModel: Int = CarInfo.CAR_ZOE_Q210.toInt(),
    val miles: Boolean = false,
    val safeDrivingMode: Boolean = true,
    val theme: ThemeMode = ThemeMode.DEFAULT,
    val uiStyle: UiStyle = UiStyle.DEFAULT,
    /** The eco and high consumption limits of the driving screens, in kW (always [EcoThresholds.coerced]). */
    val ecoLimitKw: Int = EcoThresholds.DEFAULT.ecoLimitKw,
    val highLimitKw: Int = EcoThresholds.DEFAULT.highLimitKw,
    val toastLevel: MessageLevel = MessageLevel.DEFAULT,
    val startupChoices: List<SettingChoice> = emptyList(),
    val startup: String? = null,
    val debugLog: Boolean = false,
    val fieldLog: Boolean = false,
    /** "Version:… (type-branch) Build:…"; the title of the info row. */
    val versionInfo: String = "",
    val dialog: SettingsDialog? = null,
    val bleScan: BleScanState? = null,
) {
    fun isOn(setting: SwitchSetting): Boolean = when (setting) {
        SwitchSetting.ISOTP_FIELDS -> isotpFields
        SwitchSetting.BACKGROUND_MODE -> backgroundMode
        SwitchSetting.MILES -> miles
        SwitchSetting.SAFE_DRIVING_MODE -> safeDrivingMode
        SwitchSetting.DEBUG_LOG -> debugLog
        SwitchSetting.FIELD_LOG -> fieldLog
    }

    fun with(setting: SwitchSetting, on: Boolean): SettingsState = when (setting) {
        SwitchSetting.ISOTP_FIELDS -> copy(isotpFields = on)
        SwitchSetting.BACKGROUND_MODE -> copy(backgroundMode = on)
        SwitchSetting.MILES -> copy(miles = on)
        SwitchSetting.SAFE_DRIVING_MODE -> copy(safeDrivingMode = on)
        SwitchSetting.DEBUG_LOG -> copy(debugLog = on)
        SwitchSetting.FIELD_LOG -> copy(fieldLog = on)
    }
}

sealed interface SettingsIntent {
    data class OpenDialog(val dialog: SettingsDialog) : SettingsIntent

    /** Back, outside the dialog or its "Cancel": nothing changes. */
    data object DismissDialog : SettingsIntent

    data class Pick(val setting: ChoiceSetting, val value: String) : SettingsIntent

    data class SetDeviceAddress(val address: String) : SettingsIntent

    data class Toggle(val setting: SwitchSetting, val on: Boolean) : SettingsIntent

    /** The positive (true) or negative button of a warning. */
    data class AnswerWarning(val yes: Boolean) : SettingsIntent

    data class PickBleDongle(val index: Int) : SettingsIntent

    data object CancelBleScan : SettingsIntent

    /** Android asked to switch Bluetooth on (whatever the answer): list the devices again. */
    data object BluetoothRequestDone : SettingsIntent

    data class ScanPermissionResult(val granted: Boolean) : SettingsIntent

    data object ClearCache : SettingsIntent

    data object ConfigureCustomButtons : SettingsIntent

    /** Back or the up arrow: save, then leave. */
    data object Done : SettingsIntent

    /** "Cancel" in the menu: leave; the switches and the device are stored already. */
    data object Cancel : SettingsIntent
}

sealed interface SettingsEffect {
    /** Leave the screen; [saved]: re-apply the theme. */
    data class Close(val saved: Boolean) : SettingsEffect

    data object RequestEnableBluetooth : SettingsEffect

    data object RequestScanPermission : SettingsEffect

    data object OpenBluetoothSettings : SettingsEffect

    data object OpenCustomButtons : SettingsEffect

    /** The theme or the screen style was picked (and saved): apply it now, the settings stay open. */
    data object ApplyAppearance : SettingsEffect
}

/**
 * `SettingsActivity.SettingsFragment` as a ViewModel. What it stores and when, as the preferences did:
 * - at once: the switches, the device address and type (also the ones the device list sets when
 *   the screen opens), the name of a WiFi, BLE or USB dongle picked from the list;
 * - on [SettingsIntent.Done]: the device name (the label of the chosen entry) and the HTTP gateway,
 *   the car model, toast level and startup screen (the lists without storage of their own);
 * - a picked theme or style saves all of these at once, so it shows while the settings are open.
 */
@Suppress("TooManyFunctions") // one function per setting, as the fragment
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val dongles: DongleFinder,
    private val startupScreens: StartupScreens,
    private val app: SettingsAppInfo,
    private val messages: UserMessages,
    private val logger: Logger,
    private val scanDurationMs: Long = BLE_SCAN_DURATION_MS,
    connectionGuide: Boolean = false,
) : MviViewModel<SettingsState, SettingsIntent, SettingsEffect>() {

    private val mutableState = MutableStateFlow(SettingsState(versionInfo = app.versionInfo))
    override val state: StateFlow<SettingsState> = mutableState.asStateFlow()

    private var scan: Job? = null

    /**
     * The settings opened as a guide (the connection icon without a dongle): the connection list
     * opens at once, picking a dongle saves and closes the screen. Dismissing the list ends it.
     */
    private var guide = connectionGuide

    init {
        loadDeviceSettings()
        loadOtherSettings()
        if (connectionGuide) openChoice(ChoiceSetting.DEVICE)
    }

    private fun openChoice(setting: ChoiceSetting) = mutableState.update { it.copy(dialog = SettingsDialog.Choice(setting)) }

    private fun loadDeviceSettings() {
        when (dongles.bluetoothState()) {
            BluetoothState.MISSING -> messages.show(UserMessage.Resource(R.string.toast_NoBluetooth))
            BluetoothState.OFF -> sendEffect(SettingsEffect.RequestEnableBluetooth)
            BluetoothState.ON -> Unit
        }
        val devices = deviceChoices()
        val address = settings[SettingKeys.deviceAddress].orEmpty()
        val name = settings[SettingKeys.deviceName].orEmpty()
        val type = settings[SettingKeys.deviceType].orEmpty()
        val device = when {
            name.lowercase(Locale.getDefault()).startsWith(NAME_HTTP_GATEWAY) -> DeviceTypes.HTTP_GATEWAY
            type == DeviceTypes.ELM_WIFI || address.startsWith(WifiTransport.ADDRESS_PREFIX) -> VALUE_WIFI
            type == DeviceTypes.USB || address.startsWith(UsbTransport.ADDRESS_PREFIX) -> address
            address.isEmpty() -> devices.first().value
            else -> address
        }
        mutableState.update {
            it.copy(
                devices = devices,
                device = device,
                deviceAddress = address,
                isotpFields = settings[SettingKeys.useIsotpFields] ?: false,
                backgroundMode = settings[SettingKeys.backgroundMode] ?: false,
            )
        }
        // fill address, type and ISOTP from the stored device (no user selection)
        applyDevice(name, address, userSelection = false)
    }

    private fun loadOtherSettings() {
        val startupChoices = startupScreens.choices()
        val startupTab = settings.startupTab
        val startupScreen = settings.startupScreen
        val startup = when {
            startupTab != null -> StartupScreens.valueOf(startupTab)
            startupScreen != null -> startupScreen
            else -> startupChoices.firstOrNull()?.value
        }
        mutableState.update {
            it.copy(
                carModel = settings[SettingKeys.carModel] ?: CarInfo.CAR_ZOE_Q210.toInt(),
                miles = settings[SettingKeys.useMiles] ?: false,
                safeDrivingMode = settings[SettingKeys.safeDrivingMode] ?: true,
                theme = settings.themeMode,
                uiStyle = settings.uiStyle,
                ecoLimitKw = settings.ecoThresholds.ecoLimitKw,
                highLimitKw = settings.ecoThresholds.highLimitKw,
                toastLevel = MessageLevel.fromValue(settings[SettingKeys.toastLevel]) ?: MessageLevel.DEFAULT,
                startupChoices = startupChoices,
                startup = startup,
                debugLog = settings[SettingKeys.debugLog] ?: SettingKeys.logsOnByDefault,
                fieldLog = settings[SettingKeys.fieldLog] ?: SettingKeys.logsOnByDefault,
            )
        }
    }

    /** The paired devices, the HTTP gateway, WiFi, the BLE dongle chosen before, scan, pair, the USB ports. */
    private fun deviceChoices(): List<SettingChoice> = buildList {
        addAll(dongles.pairedDevices())
        add(SettingChoice("HTTP Gateway\n-", DeviceTypes.HTTP_GATEWAY))
        // WiFi ELM327 dongles: connect the phone to the dongle's WiFi network first; the address
        // (IP:port) can be changed in the device address field
        add(SettingChoice("WiFi ELM327\n" + WifiTransport.DEFAULT_HOST + ":" + WifiTransport.DEFAULT_PORT, VALUE_WIFI))
        // BLE dongles are not paired, so the one chosen before is not listed above
        val storedAddress = settings[SettingKeys.deviceAddress].orEmpty()
        if (storedAddress.startsWith(BleTransport.ADDRESS_PREFIX)) {
            add(SettingChoice(settings[SettingKeys.deviceName] ?: "BLE dongle", storedAddress))
        }
        add(SettingChoice("+ Scan for BLE dongles…\n", VALUE_SCAN_BLE))
        // only paired devices are listed above
        add(SettingChoice("+ Pair new Bluetooth device…\n", VALUE_PAIR_NEW))
        addAll(dongles.usbDevices())
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.OpenDialog -> mutableState.update { it.copy(dialog = intent.dialog) }

            SettingsIntent.DismissDialog -> {
                guide = false
                closeDialog()
            }

            is SettingsIntent.Pick -> pick(intent.setting, intent.value)

            is SettingsIntent.SetDeviceAddress -> setDeviceAddress(intent.address)

            is SettingsIntent.Toggle -> toggle(intent.setting, intent.on)

            is SettingsIntent.AnswerWarning -> answerWarning(intent.yes)

            is SettingsIntent.PickBleDongle -> pickBleDongle(intent.index)

            SettingsIntent.CancelBleScan -> {
                stopBleScan()
                // back to the connection list to pick another way
                if (guide) openChoice(ChoiceSetting.DEVICE)
            }

            SettingsIntent.BluetoothRequestDone -> mutableState.update { it.copy(devices = deviceChoices()) }

            is SettingsIntent.ScanPermissionResult -> if (intent.granted) {
                startBleScan()
            } else {
                messages.show(UserMessage.Text("Bluetooth scan permission is needed to find BLE dongles"))
            }

            SettingsIntent.ClearCache -> clearCache()

            SettingsIntent.ConfigureCustomButtons -> sendEffect(SettingsEffect.OpenCustomButtons)

            SettingsIntent.Done -> saveAndClose()

            SettingsIntent.Cancel -> sendEffect(SettingsEffect.Close(saved = false))
        }
    }

    private fun closeDialog() = mutableState.update { it.copy(dialog = null) }

    private fun saveAndClose() {
        guide = false
        save()
        sendEffect(SettingsEffect.Close(saved = true))
    }

    /** The guide ends with a picked dongle. */
    private fun guideAfterDevice() {
        if (guide) saveAndClose()
    }
    private fun pick(setting: ChoiceSetting, value: String) {
        closeDialog()
        when (setting) {
            ChoiceSetting.DEVICE -> pickDevice(value)
            ChoiceSetting.CAR_MODEL -> value.toIntOrNull()?.let { car -> mutableState.update { it.copy(carModel = car) } }
            ChoiceSetting.THEME -> ThemeMode.fromKey(value)?.let { theme -> applyAppearance { it.copy(theme = theme) } }
            ChoiceSetting.UI_STYLE -> UiStyle.fromKey(value)?.let { style -> applyAppearance { it.copy(uiStyle = style) } }
            ChoiceSetting.TOAST_LEVEL -> MessageLevel.fromValue(value.toIntOrNull())?.let { level -> mutableState.update { it.copy(toastLevel = level) } }
            ChoiceSetting.STARTUP -> mutableState.update { it.copy(startup = value) }
            ChoiceSetting.ECO_LIMIT -> value.toIntOrNull()?.let { eco -> setEcoThresholds(eco, mutableState.value.highLimitKw) }
            ChoiceSetting.HIGH_LIMIT -> value.toIntOrNull()?.let { high -> setEcoThresholds(mutableState.value.ecoLimitKw, high) }
        }
    }

    /**
     * The theme and the style show at once: everything picked so far is saved (a new night mode
     * recreates the activity, a new style rebuilds the screens), then the activity applies it.
     */
    private fun applyAppearance(change: (SettingsState) -> SettingsState) {
        val before = mutableState.value
        mutableState.update(change)
        if (mutableState.value == before) return
        save()
        sendEffect(SettingsEffect.ApplyAppearance)
    }

    /** Both limits at once; [EcoThresholds.coerced] keeps the eco limit below the high one. */
    private fun setEcoThresholds(eco: Int, high: Int) {
        val thresholds = EcoThresholds(eco, high).coerced()
        mutableState.update { it.copy(ecoLimitKw = thresholds.ecoLimitKw, highLimitKw = thresholds.highLimitKw) }
    }

    private fun pickDevice(value: String) {
        when (value) {
            // pairing is done in Android's Bluetooth settings; the list is refreshed when the settings open again
            VALUE_PAIR_NEW -> sendEffect(SettingsEffect.OpenBluetoothSettings)

            // BLE dongles are not paired, they are found by a scan
            VALUE_SCAN_BLE -> startBleScan()

            else -> {
                val label = mutableState.value.devices.firstOrNull { it.value == value }?.label ?: return
                applyDevice(label, value, userSelection = true)
                mutableState.update { it.copy(device = value) }
                guideAfterDevice()
            }
        }
    }

    /** Address, type and ISOTP for the device [label] / [value]; a picked WiFi, BLE or USB dongle is stored at once. */
    private fun applyDevice(label: String, value: String, userSelection: Boolean) {
        val lowerLabel = label.lowercase(Locale.getDefault())
        val storedType = settings[SettingKeys.deviceType].orEmpty()
        when {
            lowerLabel.startsWith(NAME_HTTP_GATEWAY) ->
                showDevice(settings[SettingKeys.httpGateway].orEmpty(), addressEnabled = true, DeviceTypes.HTTP_GATEWAY, isotp = null)

            value.startsWith(WifiTransport.ADDRESS_PREFIX) || (!userSelection && storedType == DeviceTypes.ELM_WIFI) -> {
                // keep an address the user has entered before
                val storedAddress = settings[SettingKeys.deviceAddress].orEmpty()
                val address = if (storedType == DeviceTypes.ELM_WIFI && storedAddress.isNotEmpty()) storedAddress else value
                showDevice(address, addressEnabled = true, DeviceTypes.ELM_WIFI, isotp = true)
                if (userSelection) storeDevice(label, address, DeviceTypes.ELM_WIFI)
            }

            value.startsWith(BleTransport.ADDRESS_PREFIX) -> {
                showDevice(value, addressEnabled = false, DeviceTypes.ELM_BLE, isotp = true)
                if (userSelection) storeDevice(label, value, DeviceTypes.ELM_BLE)
            }

            value.startsWith(UsbTransport.ADDRESS_PREFIX) -> {
                logger.d("USB device selected: $label ($value)")
                showDevice(value, addressEnabled = false, DeviceTypes.USB, isotp = true)
                if (userSelection) storeDevice(label, value, DeviceTypes.USB)
            }

            lowerLabel.startsWith(NAME_CAN_SEE) -> showDevice(value, addressEnabled = false, DeviceTypes.CAN_SEE, isotp = false)

            else -> showDevice(value, addressEnabled = false, DeviceTypes.ELM_327, isotp = true)
        }
    }

    /** The address field, the type list and the ISOTP switch stored their values as soon as they were set. */
    private fun showDevice(address: String, addressEnabled: Boolean, type: String, isotp: Boolean?) {
        settings.edit {
            this[SettingKeys.deviceAddress] = address
            this[SettingKeys.deviceType] = type
            if (isotp != null) this[SettingKeys.useIsotpFields] = isotp
        }
        mutableState.update {
            it.copy(deviceAddress = address, deviceAddressEnabled = addressEnabled, deviceType = type, isotpFields = isotp ?: it.isotpFields)
        }
    }

    private fun storeDevice(name: String, address: String, type: String) = settings.edit {
        this[SettingKeys.deviceName] = name
        this[SettingKeys.deviceAddress] = address
        this[SettingKeys.deviceType] = type
    }

    private fun setDeviceAddress(address: String) {
        closeDialog()
        settings.edit { this[SettingKeys.deviceAddress] = address }
        mutableState.update { it.copy(deviceAddress = address) }
    }

    private fun toggle(setting: SwitchSetting, on: Boolean) {
        setSwitch(setting, on)
        val warning = when (setting) {
            SwitchSetting.SAFE_DRIVING_MODE -> SettingsDialog.SafeModeWarning.takeIf { !on }

            SwitchSetting.BACKGROUND_MODE -> SettingsDialog.BackgroundModeWarning.takeIf { on }

            // logs go to the shared storage (space is not checked)
            SwitchSetting.DEBUG_LOG, SwitchSetting.FIELD_LOG -> SettingsDialog.NoStorage(setting).takeIf { !app.storageAvailable() }

            SwitchSetting.ISOTP_FIELDS, SwitchSetting.MILES -> null
        }
        if (warning != null) mutableState.update { it.copy(dialog = warning) }
    }

    private fun setSwitch(setting: SwitchSetting, on: Boolean) {
        settings.edit { this[setting.key] = on }
        mutableState.update { it.with(setting, on) }
    }

    private fun answerWarning(yes: Boolean) {
        when (val dialog = mutableState.value.dialog) {
            SettingsDialog.SafeModeWarning -> setSwitch(SwitchSetting.SAFE_DRIVING_MODE, !yes)
            SettingsDialog.BackgroundModeWarning -> setSwitch(SwitchSetting.BACKGROUND_MODE, yes)
            is SettingsDialog.NoStorage -> setSwitch(dialog.setting, false)
            is SettingsDialog.Choice, SettingsDialog.DeviceAddress, null -> Unit
        }
        closeDialog()
    }

    /** Scans for BLE dongles for [scanDurationMs] and lets the user pick one. */
    private fun startBleScan() {
        val bluetoothOn = dongles.bluetoothState() == BluetoothState.ON
        if (bluetoothOn && !dongles.canScan()) {
            sendEffect(SettingsEffect.RequestScanPermission)
            return
        }
        // no adapter, switched off or no BLE scanner
        val results = if (bluetoothOn) dongles.scanBle() else null
        if (results == null) {
            messages.show(UserMessage.Resource(R.string.toast_NoBluetooth))
            return
        }
        scan?.cancel()
        mutableState.update { it.copy(bleScan = BleScanState()) }
        scan = viewModelScope.launch {
            withTimeoutOrNull(scanDurationMs) {
                results
                    .catch { e ->
                        if (e !is BleScanFailedException) throw e
                        logger.d("BLE scan failed: " + e.errorCode)
                        messages.show(UserMessage.Text("BLE scan failed (" + e.errorCode + ")"))
                    }
                    .collect(::addBleDongle)
                // a failed scan keeps the dialog searching until the time is up, as before
                awaitCancellation()
            }
            mutableState.update { it.copy(bleScan = it.bleScan?.copy(searching = false)) }
        }
    }

    private fun addBleDongle(dongle: BleDongle) {
        val address = BleTransport.ADDRESS_PREFIX + dongle.address
        mutableState.update { state ->
            val scanState = state.bleScan ?: return@update state
            if (scanState.dongles.any { it.value == address }) return@update state
            val choice = SettingChoice(dongle.name.trim() + " (BLE)\n" + dongle.address, address)
            val position = if (looksLikeObdDongle(dongle.name)) 0 else scanState.dongles.size
            state.copy(bleScan = scanState.copy(dongles = scanState.dongles.toMutableList().apply { add(position, choice) }))
        }
    }

    private fun stopBleScan() {
        scan?.cancel()
        scan = null
        mutableState.update { it.copy(bleScan = null) }
    }

    private fun pickBleDongle(index: Int) {
        val dongle = mutableState.value.bleScan?.dongles?.getOrNull(index) ?: return
        stopBleScan()
        applyDevice(dongle.label, dongle.value, userSelection = true)
        mutableState.update { it.copy(devices = deviceChoices(), device = dongle.value) }
        guideAfterDevice()
    }

    private fun clearCache() {
        settings.edit { clear() }
        app.clearCachedData()
        messages.show(UserMessage.Resource(R.string.toast_CacheCleared))
    }

    /** `saveSettings`: the values of the lists that have no storage of their own. */
    private fun save() {
        val state = mutableState.value
        val startup = state.startup
        settings.edit {
            val entry = state.devices.firstOrNull { it.value == state.device }?.label
            if (entry != null) {
                this[SettingKeys.deviceName] = entry
                if (entry.lowercase(Locale.getDefault()).startsWith(NAME_HTTP_GATEWAY)) {
                    this[SettingKeys.httpGateway] = state.deviceAddress.replace("http:", "https:")
                }
            }
            this[SettingKeys.carModel] = state.carModel
            this[SettingKeys.themeMode] = state.theme.key
            this[SettingKeys.uiStyle] = state.uiStyle.key
            this[SettingKeys.ecoLimitKw] = state.ecoLimitKw
            this[SettingKeys.highLimitKw] = state.highLimitKw
            this[SettingKeys.toastLevel] = state.toastLevel.value
            if (startup != null) saveStartup(startup)
            remove(SettingKeys.deviceChoice)
        }
    }

    /** A tab ("tab:technical") or a screen; a screen also stores its tab, so the menu opens there below it. */
    private fun SettingsEditor.saveStartup(startup: String) {
        val tab = StartupScreens.tabOf(startup)
        if (tab != null) {
            remove(SettingKeys.startupScreen)
            this[SettingKeys.startupTab] = tab.key
            return
        }
        val menu = startupScreens.menuOf(startup)
        if (menu != null) this[SettingKeys.startupTab] = menu.key else remove(SettingKeys.startupTab)
        this[SettingKeys.startupScreen] = startup
    }

    companion object {
        /** Device labels that select the HTTP gateway and the CanSee dongle (compared in lower case). */
        const val NAME_HTTP_GATEWAY = "http gateway"
        const val NAME_CAN_SEE = "cansee"

        /** The WiFi entry of the device list. */
        const val VALUE_WIFI = WifiTransport.ADDRESS_PREFIX + WifiTransport.DEFAULT_HOST + ":" + WifiTransport.DEFAULT_PORT
        const val VALUE_SCAN_BLE = "SCAN_BLE"
        const val VALUE_PAIR_NEW = "PAIR_NEW"

        const val BLE_SCAN_DURATION_MS = 15_000L

        /** The car model list: labels and `CarInfo.CAR_*` values. */
        val CAR_MODELS: List<SettingChoice> = listOf(
            SettingChoice("ZOE Q210 (ZE22)", CarInfo.CAR_ZOE_Q210.toString()),
            SettingChoice("ZOE R240 (ZE22)", CarInfo.CAR_ZOE_R240.toString()),
            SettingChoice("ZOE Q90 (ZE40)", CarInfo.CAR_ZOE_Q90.toString()),
            SettingChoice("ZOE R90/R110 (ZE40)", CarInfo.CAR_ZOE_R90.toString()),
            SettingChoice("ZOE Ph2 R110/R135 (ZE50)", CarInfo.CAR_X10PH2.toString()),
            SettingChoice("DACIA SPRING", CarInfo.CAR_SPRING.toString()),
            SettingChoice("TWINGO 3 Ph2 (unsupported)", CarInfo.CAR_TWINGO.toString()),
            SettingChoice("TWIZY (unsupported)", CarInfo.CAR_TWIZY.toString()),
        )

        /** The toast levels in the order of `@array/displayToastLevel_entries`. */
        val TOAST_LEVELS: List<MessageLevel> = listOf(MessageLevel.ALWAYS, MessageLevel.DONGLE, MessageLevel.DONGLE_AND_CAR)

        private val OBD_DONGLE_HINTS = listOf("OBD", "ELM", "VLINK", "VGATE", "ICAR", "VEEPEAK", "KONNWEI", "CAR", "V-LINK", "IOS-", "ANDROID-")

        fun looksLikeObdDongle(name: String): Boolean {
            val upper = name.uppercase(Locale.getDefault())
            return OBD_DONGLE_HINTS.any { upper.contains(it) }
        }
    }
}
