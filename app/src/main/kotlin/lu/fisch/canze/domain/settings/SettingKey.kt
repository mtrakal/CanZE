package lu.fisch.canze.domain.settings

import lu.fisch.canze.BuildConfig

/**
 * One stored setting: its [name] (the key of the former SharedPreferences file
 * `lu.fisch.canze.settings`, which the DataStore migration keeps) and the type of its value.
 * [cast] gives null for a value of another type, as old app versions stored some settings with
 * other types (e.g. `destOdo` as an integer).
 */
sealed class SettingKey<T : Any>(val name: String) {
    abstract fun cast(value: Any?): T?

    class Text(name: String) : SettingKey<String>(name) {
        override fun cast(value: Any?): String? = value as? String
    }

    class Flag(name: String) : SettingKey<Boolean>(name) {
        override fun cast(value: Any?): Boolean? = value as? Boolean
    }

    class Number(name: String) : SettingKey<Int>(name) {
        override fun cast(value: Any?): Int? = value as? Int
    }

    class Decimal(name: String) : SettingKey<Float>(name) {
        override fun cast(value: Any?): Float? = value as? Float
    }

    class TextSet(name: String) : SettingKey<Set<String>>(name) {
        override fun cast(value: Any?): Set<String>? = (value as? Set<*>)?.filterIsInstance<String>()?.toSet()
    }

    override fun equals(other: Any?): Boolean = other is SettingKey<*> && other::class == this::class && other.name == name

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = name
}

/** All stored settings, under the key names the app has always used (`SettingsActivity.SETTING_*` before 4.6). */
object SettingKeys {
    // device
    val deviceName = SettingKey.Text("btDeviceName")
    val deviceType = SettingKey.Text("btDeviceType")
    val deviceAddress = SettingKey.Text("btDeviceAddress")
    val httpGateway = SettingKey.Text("btHttpGateway")
    val useIsotpFields = SettingKey.Flag("btUseIsotp")
    val backgroundMode = SettingKey.Flag("btUseBackgroundMode")

    /** The device list of the old settings screen; never stored on purpose, removed on save. */
    val deviceChoice = SettingKey.Text("btDeviceChoice")

    // car
    val carModel = SettingKey.Number("carModel")
    val useMiles = SettingKey.Flag("carUseMiles")

    // security
    val safeDrivingMode = SettingKey.Flag("securitySafeMode")

    // display

    /** The colour theme: its `ThemeMode.key`. (The former number `displayTheme` is moved by `ThemeModeMigration`.) */
    val themeMode = SettingKey.Text("displayThemeMode")

    /** The screen style: its `UiStyle.key`. */
    val uiStyle = SettingKey.Text("displayUiStyle")
    val toastLevel = SettingKey.Number("displayToastLevel")

    /** The screen to open at start: its `ScreenCatalog` key. */
    val startupScreen = SettingKey.Text("displayStartupScreen")

    /** The main menu tab to open at start: its `HomeTab.key`. */
    val startupTab = SettingKey.Text("displayStartupTab")

    // logging
    val debugLog = SettingKey.Flag("loggingDebugLog")
    val fieldLog = SettingKey.Flag("loggingFieldLog")
    val useSdCard = SettingKey.Flag("loggingUseSdCard")

    /** The debug log and the field log are on until switched off in debug builds, so a test drive is never lost. */
    val logsOnByDefault: Boolean = BuildConfig.DEBUG

    // app
    val oldSettingsMigrated = SettingKey.Flag("appOldSettingsMigrated")
    val disclaimerSeen = SettingKey.Flag("appDisclaimerSeen")
    val appVersion = SettingKey.Text("appVersion")

    // screens

    /** Driving: the odometer at the destination and the start of the trip consumption. */
    val destinationOdometer = SettingKey.Decimal("destOdo")
    val savedTripStart = SettingKey.Decimal("savedTripStart")
    val startDistance = SettingKey.Decimal("startBdistance")
    val startEnergy = SettingKey.Decimal("startBenergy")

    /** Driving: the eco limit and the high consumption limit of the power colours, in kW (`EcoThresholds`). */
    val ecoLimitKw = SettingKey.Number("drivingEcoLimitKw")
    val highLimitKw = SettingKey.Number("drivingHighLimitKw")

    /** Driving HUD: the windshield mirror is on (the picture is flipped). */
    val hudMirror = SettingKey.Flag("drivingHudMirror")

    /** Range: the loss in percent. */
    val rangeLoss = SettingKey.Number("loss")

    /** Data logger: the logged fields (SIDs) and their intervals (seconds), as two unordered sets. */
    val loggingFields = SettingKey.TextSet("loggingFields")
    val loggingIntervals = SettingKey.TextSet("loggingIntervals")

    /** The custom tab: the `ScreenCatalog` keys of its screens, comma separated, in tab order. */
    val customScreens = SettingKey.Text("customTabScreens")
}

/** The stored device types (`btDeviceType`). */
object DeviceTypes {
    const val HTTP_GATEWAY = "Http"
    const val ELM_327 = "ELM327"
    const val CAN_SEE = "CanSee"
    const val USB = "USB"
    const val ELM_WIFI = "ELM327Wifi"
    const val ELM_BLE = "ELM327Ble"
}
