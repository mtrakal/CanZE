package lu.fisch.canze.ui.settings

import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.data.settings.AndroidDongleFinder
import lu.fisch.canze.data.settings.CatalogStartupScreens
import lu.fisch.canze.data.settings.appVersionInfo
import lu.fisch.canze.data.settings.clearCachedData
import lu.fisch.canze.data.settings.storageAvailable
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.components.LocalSettingRowColors
import lu.fisch.canze.ui.components.SettingCategory
import lu.fisch.canze.ui.components.SettingRow
import lu.fisch.canze.ui.components.SettingSwitchRow
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.modernSettingRowColors
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The settings (was `SettingsActivity`); [onOpen] puts "Configure custom fragment" on top. */
@Composable
fun SettingsRoute(
    onClose: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    modern: Boolean = false,
    viewModel: SettingsViewModel = LocalContext.current.applicationContext.let { context ->
        viewModel { settingsViewModel(context) }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val close by rememberUpdatedState(onClose)
    val open by rememberUpdatedState(onOpen)
    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onIntent(SettingsIntent.BluetoothRequestDone)
    }
    val scanPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        viewModel.onIntent(SettingsIntent.ScanPermissionResult(results.isNotEmpty() && results.values.all { it }))
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.Close -> {
                    // the theme may have changed
                    if (effect.saved) CanZeApplication.container.darkModeHandler?.handleDarkMode()
                    close()
                }

                SettingsEffect.RequestEnableBluetooth -> try {
                    enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (e: ActivityNotFoundException) {
                    AppLog.d("Cannot ask to switch Bluetooth on: " + e.message)
                } catch (e: SecurityException) {
                    AppLog.d("Cannot ask to switch Bluetooth on: " + e.message)
                }

                SettingsEffect.RequestScanPermission -> scanPermission.launch(AndroidDongleFinder.scanPermissions())

                SettingsEffect.OpenBluetoothSettings -> context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

                SettingsEffect.OpenCustomButtons -> open(Screen.SettingsCustom)
            }
        }
    }
    // the back gesture and the up arrow save; "Cancel" in the menu does not
    BackHandler { viewModel.onIntent(SettingsIntent.Done) }
    val scheme = MaterialTheme.colorScheme
    SettingsScaffold(
        title = stringResource(Screen.Settings.title),
        onBack = { viewModel.onIntent(SettingsIntent.Done) },
        onCancel = { viewModel.onIntent(SettingsIntent.Cancel) },
        modifier = modifier,
        containerColor = if (modern) scheme.surface else CanzeTheme.colors.background,
        appBarColor = if (modern) scheme.surface else CanzeTheme.colors.appBar,
        onAppBarColor = if (modern) scheme.onSurface else CanzeTheme.colors.onAppBar,
    ) {
        // the modern style (inside ModernTheme) draws the same rows in the Material colours
        CompositionLocalProvider(LocalSettingRowColors provides if (modern) modernSettingRowColors() else null) {
            SettingsScreen(state, viewModel::onIntent)
        }
    }
}

internal fun settingsViewModel(context: Context): SettingsViewModel {
    val container = CanZeApplication.container
    return SettingsViewModel(
        settings = container.settingsRepository,
        dongles = AndroidDongleFinder(context, container.logger),
        startupScreens = CatalogStartupScreens(context),
        app = SettingsAppInfo(appVersionInfo(context), ::storageAvailable) { clearCachedData(context) },
        messages = container.messages,
        logger = container.logger,
        connectionGuide = container.pendingConnectionGuide.also { container.pendingConnectionGuide = false },
    )
}

/** `fragment_settings_main.xml` 1:1 (the hidden CanSee and logger rows left out); dialogs on top. */
@Composable
fun SettingsScreen(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val notSet = stringResource(R.string.setting_not_set)
    val choices = settingsChoices(state)
    val summary = { setting: ChoiceSetting -> choices.getValue(setting).firstOrNull { it.value == state.valueOf(setting) }?.label ?: notSet }
    LazyColumn(modifier.fillMaxSize(), state = listState) {
        deviceSettings(state, summary, notSet, onIntent)
        carAndDisplaySettings(state, summary, onIntent)
        loggingAndInfo(state, onIntent)
    }
    SettingsDialogs(state, choices, onIntent)
}

private fun open(onIntent: (SettingsIntent) -> Unit, setting: ChoiceSetting) = onIntent(SettingsIntent.OpenDialog(SettingsDialog.Choice(setting)))

private fun toggle(onIntent: (SettingsIntent) -> Unit, setting: SwitchSetting): (Boolean) -> Unit = { onIntent(SettingsIntent.Toggle(setting, it)) }

private fun LazyListScope.deviceSettings(state: SettingsState, summary: (ChoiceSetting) -> String, notSet: String, onIntent: (SettingsIntent) -> Unit) {
    item { SettingCategory(stringResource(R.string.label_Settings_Device), divider = false) }
    item {
        SettingRow(stringResource(R.string.label_RemoteDevice), summary(ChoiceSetting.DEVICE), onClick = { open(onIntent, ChoiceSetting.DEVICE) })
    }
    item {
        SettingRow(
            stringResource(R.string.label_DeviceAddress),
            state.deviceAddress.ifEmpty { notSet },
            onClick = { onIntent(SettingsIntent.OpenDialog(SettingsDialog.DeviceAddress)) },
            enabled = state.deviceAddressEnabled,
        )
    }
    item {
        // the type follows the chosen device: the list is always disabled
        val types = stringArrayResource(R.array.btDeviceType_entries).zip(stringArrayResource(R.array.btDeviceType_values))
        val type = types.firstOrNull { it.second == state.deviceType }?.first ?: notSet
        SettingRow(stringResource(R.string.label_DeviceType), type, onClick = null, enabled = false)
    }
    item { SettingSwitchRow(stringResource(R.string.label_AltFields), state.isotpFields, toggle(onIntent, SwitchSetting.ISOTP_FIELDS)) }
    item {
        SettingSwitchRow(stringResource(R.string.label_BluetoothBackgroundMode), state.backgroundMode, toggle(onIntent, SwitchSetting.BACKGROUND_MODE))
    }
}

private fun LazyListScope.carAndDisplaySettings(state: SettingsState, summary: (ChoiceSetting) -> String, onIntent: (SettingsIntent) -> Unit) {
    item { SettingCategory(stringResource(R.string.label_Car)) }
    item {
        SettingRow(stringResource(R.string.label_CarModel), summary(ChoiceSetting.CAR_MODEL), onClick = { open(onIntent, ChoiceSetting.CAR_MODEL) })
    }
    item {
        SettingSwitchRow(
            stringResource(R.string.label_DistanceUnit),
            state.miles,
            toggle(onIntent, SwitchSetting.MILES),
            summary = stringResource(if (state.miles) R.string.label_Miles else R.string.label_Kilometers),
        )
    }

    item { SettingCategory(stringResource(R.string.label_Security)) }
    item { SettingSwitchRow(stringResource(R.string.label_SafeDrivingMode), state.safeDrivingMode, toggle(onIntent, SwitchSetting.SAFE_DRIVING_MODE)) }

    item { SettingCategory(stringResource(R.string.label_Display)) }
    item { SettingRow(stringResource(R.string.label_Theme), summary(ChoiceSetting.THEME), onClick = { open(onIntent, ChoiceSetting.THEME) }) }
    item { SettingRow(stringResource(R.string.label_UiStyle), summary(ChoiceSetting.UI_STYLE), onClick = { open(onIntent, ChoiceSetting.UI_STYLE) }) }
    item { SettingRow(stringResource(R.string.label_EcoLimit), summary(ChoiceSetting.ECO_LIMIT), onClick = { open(onIntent, ChoiceSetting.ECO_LIMIT) }) }
    item { SettingRow(stringResource(R.string.label_HighLimit), summary(ChoiceSetting.HIGH_LIMIT), onClick = { open(onIntent, ChoiceSetting.HIGH_LIMIT) }) }
    // the help text of the two limits, greyed out as it is not a setting
    item { SettingRow(stringResource(R.string.help_EcoLimits), null, onClick = null, enabled = false) }
    item {
        // a fixed summary, not the chosen level
        SettingRow(
            stringResource(R.string.label_LogLevel),
            stringResource(R.string.label_LogLevelSummary),
            onClick = { open(onIntent, ChoiceSetting.TOAST_LEVEL) },
        )
    }
    item {
        SettingRow(stringResource(R.string.label_StartupActivity), summary(ChoiceSetting.STARTUP), onClick = { open(onIntent, ChoiceSetting.STARTUP) })
    }
}

private fun LazyListScope.loggingAndInfo(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    item { SettingCategory(stringResource(R.string.label_Logging)) }
    item { SettingSwitchRow(stringResource(R.string.label_Debug), state.debugLog, toggle(onIntent, SwitchSetting.DEBUG_LOG), summary = DEBUG_LOG_SUMMARY) }
    item {
        SettingSwitchRow(
            stringResource(R.string.label_Fields),
            state.fieldLog,
            toggle(onIntent, SwitchSetting.FIELD_LOG),
            summary = stringResource(R.string.help_Fields),
        )
    }

    item { SettingCategory(stringResource(R.string.label_Actions)) }
    item { SettingRow(stringResource(R.string.label_ClearCachedData), null, onClick = { onIntent(SettingsIntent.ClearCache) }) }
    item {
        SettingRow(stringResource(R.string.label_ConfigureCustomFragment), null, onClick = { onIntent(SettingsIntent.ConfigureCustomButtons) })
    }

    item { SettingCategory(stringResource(R.string.label_Info)) }
    item { SettingRow(state.versionInfo.ifEmpty { stringResource(R.string.version) }, null, onClick = null) }
}

/** The summary of the debug log switch (a text in `fragment_settings_main.xml`, not a resource). */
private const val DEBUG_LOG_SUMMARY = "Logs go to the internal shared storage, folder CanZE"

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.label_ThemeFollowSystem
    ThemeMode.DARK -> R.string.label_ThemeDark
    ThemeMode.LIGHT -> R.string.label_ThemeLight
    ThemeMode.DYNAMIC -> R.string.label_ThemeDynamic
}

/** The entries of each list. */
@Composable
@ReadOnlyComposable
private fun settingsChoices(state: SettingsState): Map<ChoiceSetting, List<SettingChoice>> {
    val themes = ThemeMode.available(Build.VERSION.SDK_INT).map { SettingChoice(stringResource(it.labelRes()), it.key) }
    val uiStyles = listOf(
        SettingChoice(stringResource(R.string.label_UiStyleClassic), UiStyle.CLASSIC.key),
        SettingChoice(stringResource(R.string.label_UiStyleModern), UiStyle.MODERN.key),
    )
    val toastLevels = stringArrayResource(R.array.displayToastLevel_entries)
    return mapOf(
        ChoiceSetting.DEVICE to state.devices,
        ChoiceSetting.CAR_MODEL to SettingsViewModel.CAR_MODELS,
        ChoiceSetting.THEME to themes,
        ChoiceSetting.UI_STYLE to uiStyles,
        ChoiceSetting.TOAST_LEVEL to toastLevels.zip(SettingsViewModel.TOAST_LEVELS) { label, level -> SettingChoice(label, level.value.toString()) },
        ChoiceSetting.STARTUP to state.startupChoices,
        ChoiceSetting.ECO_LIMIT to kwChoices(EcoThresholds.ECO_RANGE),
        ChoiceSetting.HIGH_LIMIT to kwChoices(EcoThresholds.HIGH_RANGE),
    )
}

/** The limits in kW in steps of 5; the value is the number as text, the label the same. */
private val kwChoices: (IntRange) -> List<SettingChoice> = { range -> range.step(5).map { SettingChoice(it.toString(), it.toString()) } }

internal fun SettingsState.valueOf(setting: ChoiceSetting): String? = when (setting) {
    ChoiceSetting.DEVICE -> device
    ChoiceSetting.CAR_MODEL -> carModel.toString()
    ChoiceSetting.THEME -> theme.key
    ChoiceSetting.UI_STYLE -> uiStyle.key
    ChoiceSetting.TOAST_LEVEL -> toastLevel.value.toString()
    ChoiceSetting.STARTUP -> startup
    ChoiceSetting.ECO_LIMIT -> ecoLimitKw.toString()
    ChoiceSetting.HIGH_LIMIT -> highLimitKw.toString()
}

private val previewState = SettingsState(
    devices = listOf(
        SettingChoice("HTTP Gateway\n-", "Http"),
        SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
    ),
    device = SettingsViewModel.VALUE_WIFI,
    deviceAddress = "10.0.2.2:35000",
    deviceAddressEnabled = true,
    deviceType = "ELM327Wifi",
    isotpFields = true,
    carModel = CarInfo.CAR_SPRING.toInt(),
    startupChoices = listOf(SettingChoice("-- Main --", "tab:main")),
    startup = "tab:main",
    debugLog = true,
    versionInfo = "Version:1.68 (debug-debug) Build:2026-11-06 14:57:36",
)

@PreviewAll
@Composable
private fun SettingsScreenPreview() = CanzePreview(showWholeScreen = true) {
    SettingsScreen(previewState, onIntent = {})
}
